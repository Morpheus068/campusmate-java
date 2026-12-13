package com.campusmate.controller;

import com.campusmate.AppContext;
import com.campusmate.json.JsonObject;
import com.campusmate.model.enums.Role;
import com.campusmate.web.Router;
import java.util.List;

/** All /api/teacher/** endpoints. Only TEACHER role; services also check course ownership. */
public class TeacherController extends Controller {

    public TeacherController(AppContext app) { super(app); }

    @Override
    public void register(Router r) {
        Role T = Role.TEACHER;
        r.get("/api/teacher/dashboard", ctx -> app.dashboard.teacher(ctx.teacher()), T);
        r.get("/api/teacher/courses", ctx -> app.courses.views(app.courses.coursesOfTeacher(ctx.teacher().getId())), T);
        r.get("/api/teacher/courses/{id}/students", ctx -> {
            app.courses.requireManageable(ctx.user(), ctx.param("id"));
            return app.courses.studentsOf(ctx.param("id")).stream()
                    .map(s -> JsonObject.of("id", s.getId(), "studentId", s.getStudentId(), "fullName", s.getFullName(),
                            "email", s.getEmail(), "batch", s.getBatch(), "section", s.getSection()))
                    .collect(java.util.stream.Collectors.toList());
        }, T);
        r.get("/api/teacher/routine", ctx -> app.courses.routine(app.courses.coursesOfTeacher(ctx.teacher().getId())), T);

        r.get("/api/teacher/attendance", ctx -> app.attendance.courseReport(ctx.user(), ctx.query("courseId")), T);
        r.post("/api/teacher/attendance", ctx -> created("Attendance saved", app.attendance.record(ctx.user(), ctx.json()).toApiJson()), T);

        r.get("/api/teacher/assignments", ctx -> app.assignments.forTeacher(ctx.teacher()), T);
        r.post("/api/teacher/assignments", ctx -> created("Assignment published", app.assignments.save(ctx.user(), null, ctx.json()).toApiJson()), T);
        r.put("/api/teacher/assignments/{id}", ctx -> ok("Assignment updated", app.assignments.save(ctx.user(), ctx.param("id"), ctx.json()).toApiJson()), T);
        r.delete("/api/teacher/assignments/{id}", ctx -> { app.assignments.delete(ctx.user(), ctx.param("id")); return ok("Assignment deleted", null); }, T);
        r.get("/api/teacher/assignments/{id}/submissions", ctx -> app.assignments.submissions(ctx.user(), ctx.param("id")), T);

        r.get("/api/teacher/examinations", ctx -> app.exams.forTeacher(ctx.teacher()), T);
        r.post("/api/teacher/examinations", ctx -> created("Examination saved", app.exams.save(ctx.user(), null, ctx.json()).toApiJson()), T);
        r.put("/api/teacher/examinations/{id}", ctx -> ok("Examination updated", app.exams.save(ctx.user(), ctx.param("id"), ctx.json()).toApiJson()), T);
        r.delete("/api/teacher/examinations/{id}", ctx -> { app.exams.delete(ctx.user(), ctx.param("id")); return ok("Examination deleted", null); }, T);

        r.get("/api/teacher/marks", ctx -> app.marks.forCourse(ctx.user(), ctx.query("courseId")), T);
        r.post("/api/teacher/marks", ctx -> ok("Marks saved as draft", app.marks.saveDraft(ctx.user(), ctx.json()).size()), T);
        r.post("/api/teacher/marks/submit", ctx -> ok("Marks submitted for approval", app.marks.submit(ctx.user(), ctx.json()).size()), T);
        r.get("/api/teacher/performance", ctx -> app.marks.performance(ctx.user(), ctx.query("courseId"), app.attendance), T);

        r.get("/api/teacher/announcements", ctx -> app.announcements.byAuthor(ctx.user()), T);
        r.post("/api/teacher/announcements", ctx -> {
            JsonObject b = ctx.json();
            b.put("scope", "COURSE");
            return created("Announcement published", app.announcements.create(ctx.user(), b).toApiJson());
        }, T);
        r.delete("/api/teacher/announcements/{id}", ctx -> { app.announcements.delete(ctx.user(), ctx.param("id")); return ok("Announcement deleted", null); }, T);

        r.get("/api/teacher/evaluations", ctx -> {
            List<JsonObject> s = app.evaluations.summary(ctx.user().getId());
            return s.isEmpty() ? JsonObject.of("count", 0, "average", null, "comments", List.of()) : s.get(0);
        }, T);
    }
}
