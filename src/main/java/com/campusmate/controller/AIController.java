package com.campusmate.controller;

import com.campusmate.AppContext;
import com.campusmate.json.JsonObject;
import com.campusmate.web.Router;

/** /api/ai/** - CampusMate AI chat. Any logged-in role; tools depend on the role. */
public class AIController extends Controller {

    public AIController(AppContext app) { super(app); }

    @Override
    public void register(Router r) {
        r.get("/api/ai/status", ctx -> app.ai.status(ctx.user()));
        r.post("/api/ai/chat", ctx -> {
            JsonObject b = ctx.json();
            return app.ai.chat(ctx.user(), b.getString("conversationId"), b.getString("message"));
        });
        r.get("/api/ai/conversations", ctx -> app.ai.conversations(ctx.user()));
        r.get("/api/ai/conversations/{id}", ctx -> app.ai.conversation(ctx.user(), ctx.param("id")));
        r.delete("/api/ai/conversations/{id}", ctx -> { app.ai.delete(ctx.user(), ctx.param("id")); return ok("Conversation deleted", null); });
        r.delete("/api/ai/conversations", ctx -> ok("All conversations deleted", app.ai.deleteAll(ctx.user())));
        r.get("/api/ai/usage", ctx -> app.ai.usage(ctx.user()));
    }
}
