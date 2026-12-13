package com.campusmate.controller;

import com.campusmate.AppContext;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Course;
import com.campusmate.model.Enrollment;
import com.campusmate.model.Student;
import com.campusmate.model.enums.Role;
import com.campusmate.model.Course;
import com.campusmate.web.Router;
import java.util.List;
import java.util.stream.Collectors;
import java.util.List;

/** All /api/student/** endpoints plus the course catalogue. Only STUDENT role. */
public class StudentController extends Controller {

    public StudentController(AppContext app) { super(app); }

    @Override
    public void register(Router r) {
        Role S = Role.STUDENT;
        r.get("/api/student/dashboard", ctx -> app.dashboard.student(ctx.student()), S);
        r.get("/api/student/profile", ctx -> app.dashboard.profile(ctx.student()), S);
        r.get("/api/student/courses", ctx -> app.courses.views(app.courses.enrolledCourses(ctx.student().getId())), S);

        r.get("/api/courses", ctx -> {
            List<JsonObject> list = app.courses.catalogue(ctx.query("q"), ctx.query("departmentId"), ctx.query("policy"));
            if (ctx.user() instanceof Student) {
                Student s = ctx.student();
                for (JsonObject o : list) {
                    Course c = app.courses.require(o.getString("id"));
                    o.put("problems", app.enrollments.check(s, c, false));
                }
            }
            return list;
        });
        r.get("/api/courses/{id}", ctx -> app.courses.view(app.courses.require(ctx.param("id"))));

        r.get("/api/student/enrollments", ctx -> app.enrollments.historyOf(ctx.student().getId()), S);
        r.post("/api/student/enrollments", ctx -> {
            Enrollment e = app.enrollments.request(ctx.student(), ctx.json().getString("courseId"));
            return created(e.getStatus().name().equals("ENROLLED") ? "You are enrolled" : "Request sent for approval",
                    app.enrollments.views(List.of(e)).get(0));
        }, S);
        r.delete("/api/student/enrollments/{id}", ctx -> ok("Course dropped",
                app.enrollments.drop(ctx.student(), ctx.param("id")).toApiJson()), S);

        r.get("/api/student/attendance", ctx -> app.attendance.summaryForStudent(ctx.student()), S);
        r.get("/api/student/examinations", ctx -> app.exams.forStudent(ctx.student(), false), S);
        r.get("/api/student/assignments", ctx -> app.assignments.forStudent(ctx.student()), S);
        r.put("/api/student/assignments/{id}/progress", ctx -> ok("Progress saved",
                app.assignments.updateProgress(ctx.student(), ctx.param("id"), ctx.json()).toApiJson()), S);
        r.get("/api/student/results", ctx -> JsonObject.of("transcript", app.results.transcript(ctx.student()),
                "current", app.marks.publishedForStudent(ctx.student())), S);
        r.get("/api/student/routine", ctx -> {
            var cur = app.courses.currentSemester();
            String sem = cur == null ? "" : cur.getId();
            List<Course> allInSem = app.repos.courses.findWhere(c -> sem.equals(c.getSemesterId()));
            List<String> sections = allInSem.stream().map(Course::getSection)
                    .filter(sec -> sec != null && !sec.isBlank()).distinct().sorted().collect(Collectors.toList());
            String sec = ctx.query("section", "");
            List<Course> target = (sec.isBlank() || "MY".equalsIgnoreCase(sec))
                    ? app.courses.enrolledCourses(ctx.student().getId())
                    : allInSem.stream().filter(c -> sec.equalsIgnoreCase(c.getSection())).collect(Collectors.toList());
            return JsonObject.of("rows", app.courses.routine(target), "sections", sections, "selectedSection", sec.isBlank() ? "MY" : sec);
        }, S);

        r.post("/api/student/cgpa/simulate", ctx -> app.planner.simulate(ctx.student(), ctx.json()), S);
        r.get("/api/student/cgpa/plans", ctx -> app.planner.plans(ctx.student()), S);
        r.post("/api/student/cgpa/plans", ctx -> created("Plan saved", app.planner.savePlan(ctx.student(), ctx.json()).toApiJson()), S);
        r.delete("/api/student/cgpa/plans/{id}", ctx -> { app.planner.deletePlan(ctx.student(), ctx.param("id")); return ok("Plan deleted", null); }, S);

        r.get("/api/student/teacher-evaluations", ctx -> app.evaluations.eligible(ctx.student()), S);
        r.post("/api/student/teacher-evaluations", ctx -> created("Thank you for your feedback",
                app.evaluations.submit(ctx.student(), ctx.json()).getId()), S);

        r.get("/api/student/automation", ctx -> app.automation.status(), S);
        r.post("/api/student/automation/run", ctx -> {
            JsonObject res = app.automation.runFor(ctx.student());
            return ok(res.getInt("created", 0) + " new item(s) created by auto-pilot", res);
        }, S);
    }
}
