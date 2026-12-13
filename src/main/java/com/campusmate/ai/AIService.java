package com.campusmate.ai;

import com.campusmate.ai.provider.AIProvider;
import com.campusmate.ai.tools.AITool;
import com.campusmate.ai.tools.ToolRegistry;
import com.campusmate.exception.AppException;
import com.campusmate.exception.NotFoundException;
import com.campusmate.exception.RateLimitException;
import com.campusmate.exception.ServiceUnavailableException;
import com.campusmate.exception.ValidationException;
import com.campusmate.json.Json;
import com.campusmate.json.JsonObject;
import com.campusmate.model.*;
import com.campusmate.repository.Repositories;
import com.campusmate.service.AuditService;
import com.campusmate.service.CourseService;
import com.campusmate.service.SettingsService;
import com.campusmate.web.RateLimiter;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * CampusMate AI - an agent that can talk AND act.
 *
 * Loop: send the conversation + the role's tool list to the AI provider.
 * If the model asks for tools, run them in Java (with the logged-in user's
 * permissions), send the results back, and repeat until the model answers.
 * Every action is shown to the user as an "action chip" and saved.
 */
public class AIService {

    private static final Logger LOG = Logger.getLogger(AIService.class.getName());
    private static final int MAX_STEPS = 6;
    private static final int HISTORY_MESSAGES = 16;
    private static final int MAX_TOOL_RESULT_CHARS = 12000;

    private final AIProvider provider;
    private final ToolRegistry tools;
    private final Repositories repos;
    private final SettingsService settings;
    private final CourseService courses;
    private final AuditService audit;
    private final RateLimiter perMinute = new RateLimiter();

    public AIService(AIProvider provider, ToolRegistry tools, Repositories repos, SettingsService settings,
                     CourseService courses, AuditService audit) {
        this.provider = provider;
        this.tools = tools;
        this.repos = repos;
        this.settings = settings;
        this.courses = courses;
        this.audit = audit;
    }

    public JsonObject status(User user) {
        boolean ok = provider.isConfigured();
        return JsonObject.of("configured", ok, "provider", provider.name(), "model", ok ? provider.model() : null,
                "message", ok ? "CampusMate AI is ready." : "CampusMate AI is not configured. The administrator must set AI_PROVIDER, AI_API_KEY "
                        + "(and optionally AI_MODEL) in the .env file or environment and restart the server. See README → AI setup.",
                "tools", tools.toolsFor(user).stream().map(t -> JsonObject.of("name", t.getName(), "description", t.getDescription(),
                        "writes", t.writesData())).collect(Collectors.toList()),
                "usage", usage(user));
    }

    public JsonObject usage(User user) {
        AIUsage u = todayUsage(user.getId());
        int limit = settings.get().getAiDailyLimit();
        return JsonObject.of("today", u == null ? 0 : u.getRequests(), "dailyLimit", limit,
                "inputTokens", u == null ? 0 : u.getInputTokens(), "outputTokens", u == null ? 0 : u.getOutputTokens());
    }

    private AIUsage todayUsage(String userId) {
        LocalDate today = LocalDate.now();
        return repos.aiUsage.findFirst(x -> userId.equals(x.getUserId()) && today.equals(x.getDate())).orElse(null);
    }

    // ---------------------------------------------------------------- chat

    public JsonObject chat(User user, String conversationId, String message) {
        if (message == null || message.isBlank()) throw new ValidationException("Message is empty");
        if (message.length() > 4000) throw new ValidationException("Message is too long (max 4000 characters)");
        if (!provider.isConfigured()) throw new ServiceUnavailableException(status(user).getString("message"));

        int perMin = settings.get().getAiPerMinuteLimit();
        if (!perMinute.tryAcquire(user.getId(), perMin, Duration.ofMinutes(1))) {
            throw new RateLimitException("You are sending messages too fast. Please wait a minute.");
        }
        AIUsage usage = todayUsage(user.getId());
        int daily = settings.get().getAiDailyLimit();
        if (usage != null && usage.getRequests() >= daily) {
            throw new RateLimitException("You reached today's AI limit (" + daily + " messages). It resets tomorrow.");
        }

        AIConversation conv;
        if (conversationId == null || conversationId.isBlank()) {
            conv = new AIConversation();
            conv.setUserId(user.getId());
            String t = message.trim().replaceAll("\\s+", " ");
            conv.setTitle(t.length() > 60 ? t.substring(0, 60) + "…" : t);
        } else {
            conv = repos.aiConversations.findById(conversationId).filter(c -> user.getId().equals(c.getUserId()))
                    .orElseThrow(() -> new NotFoundException("Conversation"));
        }

        List<AIMessage> msgs = new ArrayList<>();
        List<JsonObject> history = conv.getMessages();
        for (JsonObject m : history.subList(Math.max(0, history.size() - HISTORY_MESSAGES), history.size())) {
            String content = m.getString("content", "");
            if (content.isBlank()) continue;
            msgs.add("user".equals(m.getString("role")) ? AIMessage.user(content) : AIMessage.assistant(content));
        }
        msgs.add(AIMessage.user(message.trim()));

        List<AITool> available = tools.toolsFor(user);
        List<JsonObject> actions = new ArrayList<>();
        long tokensIn = 0, tokensOut = 0;
        String finalText = null;
        try {
            for (int step = 0; step < MAX_STEPS; step++) {
                AIReply reply = provider.complete(systemPrompt(user), msgs, available);
                tokensIn += reply.getInputTokens();
                tokensOut += reply.getOutputTokens();
                if (!reply.wantsTools()) { finalText = reply.getText(); break; }
                msgs.add(AIMessage.assistantWithTools(reply.getText(), reply.getToolCalls()));
                for (ToolCall call : reply.getToolCalls()) msgs.add(AIMessage.toolResult(call, runTool(user, call, actions)));
            }
        } catch (AIProviderException e) {
            LOG.warning("AI provider error: " + e.getMessage());
            throw new AppException(e.getStatus() == 429 ? 429 : 502, e.getMessage());
        }
        if (finalText == null || finalText.isBlank()) {
            finalText = actions.isEmpty() ? "Sorry, I could not produce an answer. Please try rephrasing."
                    : "Done. Here is what I did: " + actions.stream().map(a -> a.getString("label")).collect(Collectors.joining("; ")) + ".";
        }

        conv.addMessage("user", message.trim(), null);
        conv.addMessage("assistant", finalText, actions);
        repos.aiConversations.save(conv);
        recordUsage(user, tokensIn, tokensOut);
        long writes = actions.stream().filter(a -> a.getBoolean("writes", false) && a.getBoolean("ok", false)).count();
        if (writes > 0) audit.log(user, "AI_ACTIONS", "AI", conv.getId(), writes + " action(s) performed by CampusMate AI");

        return JsonObject.of("conversationId", conv.getId(), "title", conv.getTitle(),
                "message", conv.getMessages().get(conv.getMessages().size() - 1),
                "usage", JsonObject.of("inputTokens", tokensIn, "outputTokens", tokensOut));
    }

    /** Runs one tool safely; errors are returned to the model as JSON so it can explain them. */
    private String runTool(User user, ToolCall call, List<JsonObject> actions) {
        AITool tool = tools.find(user, call.getName()).orElse(null);
        if (tool == null) {
            actions.add(JsonObject.of("tool", call.getName(), "label", "Unknown tool " + call.getName(), "ok", false, "writes", false));
            return Json.stringify(JsonObject.of("error", "Tool not available for this user: " + call.getName()));
        }
        String label;
        try { label = tool.label(call.getArguments()); } catch (RuntimeException e) { label = tool.getName(); }
        try {
            Object result = tool.execute(user, call.getArguments());
            actions.add(JsonObject.of("tool", tool.getName(), "label", label, "ok", true, "writes", tool.writesData()));
            String json = Json.stringify(JsonObject.of("result", result));
            return json.length() > MAX_TOOL_RESULT_CHARS ? json.substring(0, MAX_TOOL_RESULT_CHARS) + "...(truncated)" : json;
        } catch (AppException e) {
            String detail = e.getErrors().isEmpty() ? e.getMessage() : e.getMessage() + ": " + String.join("; ", e.getErrors());
            actions.add(JsonObject.of("tool", tool.getName(), "label", label + " (failed)", "ok", false, "writes", tool.writesData(), "error", detail));
            return Json.stringify(JsonObject.of("error", detail));
        } catch (Exception e) {
            LOG.warning("Tool " + tool.getName() + " crashed: " + e);
            actions.add(JsonObject.of("tool", tool.getName(), "label", label + " (failed)", "ok", false, "writes", tool.writesData()));
            return Json.stringify(JsonObject.of("error", "Internal error while running the tool"));
        }
    }

    private void recordUsage(User user, long in, long out) {
        LocalDate today = LocalDate.now();
        AIUsage u = todayUsage(user.getId());
        if (u == null) {
            u = new AIUsage();
            u.setUserId(user.getId());
            u.setDate(today);
        }
        u.record(in, out);
        repos.aiUsage.save(u);
    }

    private String systemPrompt(User user) {
        LocalDateTime now = LocalDateTime.now();
        Semester sem = courses.currentSemester();
        StringBuilder sb = new StringBuilder();
        sb.append("You are CampusMate AI, the built-in academic assistant of ").append(settings.get().getUniversityName())
          .append("'s CampusMate platform.\n\n");
        sb.append("Current date/time: ").append(now.format(DateTimeFormatter.ofPattern("EEEE, yyyy-MM-dd HH:mm")))
          .append(" (server local time). Current semester: ").append(sem == null ? "unknown" : sem.getName()).append(".\n");
        sb.append("You are talking to ").append(user.getFullName()).append(" (").append(user.getRole().getLabel())
          .append(", ID ").append(user.getCode()).append(").\n\n");
        sb.append("How to work:\n");
        sb.append("- You have tools that read this user's REAL CampusMate data and can perform actions for them. ");
        sb.append("Always use a tool to get facts about their courses, exams, assignments, attendance, results or schedule. Never invent academic data.\n");
        sb.append("- When asked to plan, organize or remind, actually do it with the tools (e.g. create_study_plan / create_reminder), ");
        sb.append("then summarize what you created. Use future dates in YYYY-MM-DDTHH:mm format and avoid times that clash with their classes.\n");
        sb.append("- Before actions that affect other people or are hard to undo (enrolling in a course, posting announcements, ");
        sb.append("creating assignments/exams, approving requests), describe what you will do and ask for a clear yes first, unless they already explicitly asked for that exact action.\n");
        sb.append("- You only have access to this user's own data. Never reveal or guess other students' private information.\n");
        sb.append("- You are also a tutor: explain programming (Java, C/C++), mathematics, physics, electronics and other subjects step by step with examples. ");
        sb.append("For assignments, guide and explain - do not just write the full graded solution to copy.\n");
        sb.append("- Reply in the same language the user writes in (English, Bangla or Banglish). Use Markdown: short paragraphs, bullet lists, tables and ```code blocks``` where useful. Be concise and friendly.\n");
        return sb.toString();
    }

    // -------------------------------------------------------- conversations

    public List<JsonObject> conversations(User user) {
        return repos.aiConversations.findWhere(c -> user.getId().equals(c.getUserId())).stream()
                .sorted(Comparator.comparing(AIConversation::getUpdatedAt).reversed())
                .map(c -> JsonObject.of("id", c.getId(), "title", c.getTitle(), "updatedAt", c.getUpdatedAt(), "messageCount", c.getMessages().size()))
                .collect(Collectors.toList());
    }

    public JsonObject conversation(User user, String id) {
        AIConversation c = repos.aiConversations.findById(id).filter(x -> user.getId().equals(x.getUserId()))
                .orElseThrow(() -> new NotFoundException("Conversation"));
        return c.toApiJson();
    }

    public void delete(User user, String id) {
        if (repos.aiConversations.deleteWhere(c -> c.getId().equals(id) && user.getId().equals(c.getUserId())) == 0) {
            throw new NotFoundException("Conversation");
        }
    }

    public int deleteAll(User user) {
        return repos.aiConversations.deleteWhere(c -> user.getId().equals(c.getUserId()));
    }
}
