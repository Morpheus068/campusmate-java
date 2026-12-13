package com.campusmate.automation;

import com.campusmate.AppContext;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Student;
import com.campusmate.model.User;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * Runs all automation rules: every hour in a background thread, when a student
 * logs in, and when someone presses "Run now". Rules are kept in a
 * List<AutomationRule> and called polymorphically.
 */
public class AutomationEngine {

    private static final Logger LOG = Logger.getLogger(AutomationEngine.class.getName());

    private final AppContext app;
    private final List<AutomationRule> rules = new ArrayList<>();
    private final Map<String, JsonObject> lastRun = new ConcurrentHashMap<>();
    private ScheduledExecutorService scheduler;

    public AutomationEngine(AppContext app) {
        this.app = app;
        rules.add(new ExamReminderRule(app));
        rules.add(new AssignmentDeadlineRule(app));
        rules.add(new LowAttendanceRule(app));
        rules.add(new OverdueAssignmentRule(app));
    }

    public void startScheduler() {
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "automation");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleWithFixedDelay(() -> {
            try {
                JsonObject r = runForAll(null);
                LOG.info("Automation run finished: " + r.getInt("created", 0) + " item(s) created");
            } catch (RuntimeException e) {
                LOG.warning("Automation run failed: " + e.getMessage());
            }
        }, 15, 3600, TimeUnit.SECONDS);
    }

    public void stop() { if (scheduler != null) scheduler.shutdownNow(); }

    public JsonObject runFor(Student student) {
        int total = 0;
        List<JsonObject> details = new ArrayList<>();
        if (app.settings.get().isAutomationEnabled()) {
            for (AutomationRule rule : rules) {
                int n;
                try {
                    n = rule.applyTo(student);
                } catch (RuntimeException e) {
                    LOG.warning("Rule " + rule.id() + " failed for " + student.getUsername() + ": " + e.getMessage());
                    n = 0;
                }
                total += n;
                details.add(JsonObject.of("rule", rule.name(), "created", n));
            }
        }
        return JsonObject.of("created", total, "rules", details, "enabled", app.settings.get().isAutomationEnabled());
    }

    public JsonObject runForAll(User triggeredBy) {
        int total = 0;
        int students = 0;
        for (Student s : app.repos.users.findStudents()) {
            if (!s.isActive()) continue;
            total += runFor(s).getInt("created", 0);
            students++;
        }
        JsonObject summary = JsonObject.of("at", LocalDateTime.now().withNano(0), "students", students, "created", total,
                "triggeredBy", triggeredBy == null ? "scheduler" : triggeredBy.getFullName());
        lastRun.put("all", summary);
        if (triggeredBy != null) app.audit.log(triggeredBy, "AUTOMATION_RUN", "Automation", null, total + " items for " + students + " students");
        return summary;
    }

    public JsonObject status() {
        List<JsonObject> list = new ArrayList<>();
        for (AutomationRule r : rules) list.add(JsonObject.of("id", r.id(), "name", r.name(), "description", r.description()));
        return JsonObject.of("enabled", app.settings.get().isAutomationEnabled(), "rules", list, "lastRun", lastRun.get("all"));
    }
}
