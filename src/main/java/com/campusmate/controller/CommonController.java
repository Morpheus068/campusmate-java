package com.campusmate.controller;

import com.campusmate.AppContext;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Teacher;
import com.campusmate.model.enums.*;
import com.campusmate.model.enums.ReminderSource;
import com.campusmate.web.Router;
import java.util.stream.Collectors;

/** Endpoints shared by every role: announcements, notifications, reminders, search, lookups. */
public class CommonController extends Controller {

    public CommonController(AppContext app) { super(app); }

    @Override
    public void register(Router r) {
        r.get("/api/announcements", ctx -> app.announcements.visibleTo(ctx.user(), ctx.queryInt("limit", 50)));

        r.get("/api/notifications", ctx -> JsonObject.of("items", app.notifications.listFor(ctx.user().getId(), ctx.queryInt("limit", 50)),
                "unread", app.notifications.unreadCount(ctx.user().getId())));
        r.post("/api/notifications/{id}/read", ctx -> { app.notifications.markRead(ctx.user().getId(), ctx.param("id")); return ok("Marked as read", null); });
        r.post("/api/notifications/read-all", ctx -> ok("All marked as read", app.notifications.markAllRead(ctx.user().getId())));
        r.delete("/api/notifications/{id}", ctx -> { app.notifications.delete(ctx.user().getId(), ctx.param("id")); return ok("Deleted", null); });

        r.get("/api/reminders", ctx -> app.reminders.listFor(ctx.user(), "true".equals(ctx.query("all"))));
        r.post("/api/reminders", ctx -> created("Reminder created", app.reminders.create(ctx.user(), ctx.json(), ReminderSource.MANUAL).toApiJson()));
        r.put("/api/reminders/{id}", ctx -> ok("Reminder updated", app.reminders.update(ctx.user(), ctx.param("id"), ctx.json()).toApiJson()));
        r.post("/api/reminders/{id}/toggle", ctx -> ok("Reminder updated", app.reminders.toggle(ctx.user(), ctx.param("id")).toApiJson()));
        r.delete("/api/reminders/{id}", ctx -> { app.reminders.delete(ctx.user(), ctx.param("id")); return ok("Reminder deleted", null); });

        r.get("/api/search", ctx -> app.dashboard.search(ctx.user(), ctx.query("q")));

        r.get("/api/lookups", ctx -> {
            JsonObject o = JsonObject.of(
                    "departments", app.repos.departments.findAll().stream().map(d -> JsonObject.of("id", d.getId(), "code", d.getCode(), "name", d.getName())).collect(Collectors.toList()),
                    "programs", app.repos.programs.findAll().stream().map(p -> JsonObject.of("id", p.getId(), "code", p.getCode(), "name", p.getName(), "departmentId", p.getDepartmentId())).collect(Collectors.toList()),
                    "semesters", app.repos.semesters.findAll().stream().map(s -> JsonObject.of("id", s.getId(), "name", s.getName(), "current", s.isCurrent())).collect(Collectors.toList()),
                    "examTypes", ExamType.values(), "markComponents", MarkComponent.values(), "reminderCategories", ReminderCategory.values(),
                    "enrollmentPolicies", EnrollmentPolicy.values(), "announcementScopes", AnnouncementScope.values(),
                    "gradeLetters", app.grading.scale().stream().map(g -> g.getLetter()).collect(Collectors.toList()),
                    "minAttendance", app.settings.get().getMinAttendancePercent(), "maxCredits", app.settings.get().getMaxCredits());
            if (ctx.user().getRole() == Role.ADMIN) {
                o.put("teachers", app.repos.users.findTeachers().stream().map((Teacher t) -> JsonObject.of("id", t.getId(), "name", t.getFullName(), "code", t.getEmployeeId())).collect(Collectors.toList()));
            }
            return o;
        });
    }
}
