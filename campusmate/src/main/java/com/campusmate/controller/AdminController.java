package com.campusmate.controller;

import com.campusmate.AppContext;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Course;
import com.campusmate.model.enums.Role;
import com.campusmate.web.RawResponse;
import com.campusmate.web.Router;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** All /api/admin/** endpoints. Only ADMIN role. */
public class AdminController extends Controller {

    public AdminController(AppContext app) { super(app); }

    @Override
    public void register(Router r) {
        Role A = Role.ADMIN;
        r.get("/api/admin/dashboard", ctx -> app.dashboard.admin(ctx.admin()), A);

        // ---- people
        r.get("/api/admin/students", ctx -> app.userAdmin.students(ctx.query("q")), A);
        r.post("/api/admin/students", ctx -> created("Student created", app.userAdmin.saveStudent(ctx.user(), null, ctx.json()).toApiJson()), A);
        r.put("/api/admin/students/{id}", ctx -> ok("Student updated", app.userAdmin.saveStudent(ctx.user(), ctx.param("id"), ctx.json()).toApiJson()), A);
        r.delete("/api/admin/students/{id}", ctx -> { app.userAdmin.delete(ctx.user(), ctx.param("id")); return ok("Student deleted", null); }, A);
        r.get("/api/admin/teachers", ctx -> app.userAdmin.teachers(ctx.query("q")), A);
        r.post("/api/admin/teachers", ctx -> created("Teacher created", app.userAdmin.saveTeacher(ctx.user(), null, ctx.json()).toApiJson()), A);
        r.put("/api/admin/teachers/{id}", ctx -> ok("Teacher updated", app.userAdmin.saveTeacher(ctx.user(), ctx.param("id"), ctx.json()).toApiJson()), A);
        r.delete("/api/admin/teachers/{id}", ctx -> { app.userAdmin.delete(ctx.user(), ctx.param("id")); return ok("Teacher deleted", null); }, A);
        r.post("/api/admin/users/{id}/reset-password", ctx -> {
            app.userAdmin.resetPassword(ctx.user(), ctx.param("id"), ctx.json().getString("password"));
            return ok("Password reset", null);
        }, A);

        // ---- academic structure
        r.get("/api/admin/departments", ctx -> app.academic.departments(), A);
        r.post("/api/admin/departments", ctx -> created("Department created", app.academic.saveDepartment(ctx.user(), null, ctx.json()).toApiJson()), A);
        r.put("/api/admin/departments/{id}", ctx -> ok("Department updated", app.academic.saveDepartment(ctx.user(), ctx.param("id"), ctx.json()).toApiJson()), A);
        r.delete("/api/admin/departments/{id}", ctx -> { app.academic.deleteDepartment(ctx.user(), ctx.param("id")); return ok("Department deleted", null); }, A);
        r.get("/api/admin/programs", ctx -> app.academic.programs(), A);
        r.post("/api/admin/programs", ctx -> created("Program created", app.academic.saveProgram(ctx.user(), null, ctx.json()).toApiJson()), A);
        r.put("/api/admin/programs/{id}", ctx -> ok("Program updated", app.academic.saveProgram(ctx.user(), ctx.param("id"), ctx.json()).toApiJson()), A);
        r.delete("/api/admin/programs/{id}", ctx -> { app.academic.deleteProgram(ctx.user(), ctx.param("id")); return ok("Program deleted", null); }, A);
        r.get("/api/admin/semesters", ctx -> app.academic.semesters(), A);
        r.post("/api/admin/semesters", ctx -> created("Semester created", app.academic.saveSemester(ctx.user(), null, ctx.json()).toApiJson()), A);
        r.put("/api/admin/semesters/{id}", ctx -> ok("Semester updated", app.academic.saveSemester(ctx.user(), ctx.param("id"), ctx.json()).toApiJson()), A);
        r.delete("/api/admin/semesters/{id}", ctx -> { app.academic.deleteSemester(ctx.user(), ctx.param("id")); return ok("Semester deleted", null); }, A);

        // ---- courses & routine
        r.get("/api/admin/courses", ctx -> {
            String sem = ctx.query("semesterId");
            return app.courses.views(app.repos.courses.findWhere(c -> sem == null || sem.isBlank() || sem.equals(c.getSemesterId())));
        }, A);
        r.post("/api/admin/courses", ctx -> created("Course created", app.courses.create(ctx.user(), ctx.json()).toApiJson()), A);
        r.put("/api/admin/courses/{id}", ctx -> ok("Course updated", app.courses.update(ctx.user(), ctx.param("id"), ctx.json()).toApiJson()), A);
        r.delete("/api/admin/courses/{id}", ctx -> { app.courses.delete(ctx.user(), ctx.param("id")); return ok("Course deleted", null); }, A);
        r.get("/api/admin/routine", ctx -> {
            var cur = app.courses.currentSemester();
            String sem = ctx.query("semesterId", cur == null ? "" : cur.getId());
            List<Course> allInSem = app.repos.courses.findWhere(c -> sem.equals(c.getSemesterId()));
            List<String> sections = allInSem.stream().map(Course::getSection)
                    .filter(sec -> sec != null && !sec.isBlank()).distinct().sorted().collect(Collectors.toList());
            String sec = ctx.query("section", sections.contains("72-T") ? "72-T" : (sections.isEmpty() ? "" : sections.get(0)));
            List<Course> filtered = "ALL".equalsIgnoreCase(sec) || sec.isBlank() ? allInSem
                    : allInSem.stream().filter(c -> sec.equalsIgnoreCase(c.getSection())).collect(Collectors.toList());
            List<JsonObject> rows = app.courses.routine(filtered);
            return JsonObject.of("rows", rows, "clashes", roomClashes(allInSem), "sections", sections, "selectedSection", sec);
        }, A);

        // ---- enrollments
        r.get("/api/admin/enrollments", ctx -> app.enrollments.adminList(ctx.query("status")), A);
        r.post("/api/admin/enrollments", ctx -> {
            JsonObject b = ctx.json();
            return created("Student enrolled", app.enrollments.adminEnroll(ctx.user(), b.getString("studentId"), b.getString("courseId")).toApiJson());
        }, A);
        r.post("/api/admin/enrollments/{id}/approve", ctx -> ok("Enrollment approved", app.enrollments.decide(ctx.user(), ctx.param("id"), true, ctx.json().getString("note")).toApiJson()), A);
        r.post("/api/admin/enrollments/{id}/reject", ctx -> ok("Enrollment rejected", app.enrollments.decide(ctx.user(), ctx.param("id"), false, ctx.json().getString("note")).toApiJson()), A);
        r.delete("/api/admin/enrollments/{id}", ctx -> { app.enrollments.adminRemove(ctx.user(), ctx.param("id")); return ok("Enrollment removed", null); }, A);

        // ---- exams & assignments (admin can manage any course)
        r.get("/api/admin/examinations", ctx -> app.exams.all(), A);
        r.post("/api/admin/examinations", ctx -> created("Examination saved", app.exams.save(ctx.user(), null, ctx.json()).toApiJson()), A);
        r.put("/api/admin/examinations/{id}", ctx -> ok("Examination updated", app.exams.save(ctx.user(), ctx.param("id"), ctx.json()).toApiJson()), A);
        r.delete("/api/admin/examinations/{id}", ctx -> { app.exams.delete(ctx.user(), ctx.param("id")); return ok("Examination deleted", null); }, A);
        r.get("/api/admin/assignments", ctx -> app.assignments.all(), A);
        r.delete("/api/admin/assignments/{id}", ctx -> { app.assignments.delete(ctx.user(), ctx.param("id")); return ok("Assignment deleted", null); }, A);

        // ---- marks & results
        r.get("/api/admin/marks", ctx -> app.marks.adminQueue(ctx.query("status")), A);
        r.post("/api/admin/marks/approve", ctx -> ok("Marks approved", app.marks.approve(ctx.user(), ctx.json()).size()), A);
        r.post("/api/admin/marks/return", ctx -> ok("Marks returned to the teacher", app.marks.returnToDraft(ctx.user(), ctx.json()).size()), A);
        r.post("/api/admin/marks/publish", ctx -> ok("Marks published to students", app.marks.publish(ctx.user(), ctx.json()).size()), A);
        r.get("/api/admin/results/preview", ctx -> app.results.preview(ctx.user(), ctx.query("courseId")), A);
        r.post("/api/admin/results/publish", ctx -> ok("Final results published",
                app.results.publishCourse(ctx.user(), ctx.json().getString("courseId"))), A);

        // ---- communication, settings, audit, data
        r.get("/api/admin/announcements", ctx -> app.announcements.all(), A);
        r.post("/api/admin/announcements", ctx -> created("Announcement published", app.announcements.create(ctx.user(), ctx.json()).toApiJson()), A);
        r.delete("/api/admin/announcements/{id}", ctx -> { app.announcements.delete(ctx.user(), ctx.param("id")); return ok("Announcement deleted", null); }, A);
        r.get("/api/admin/settings", ctx -> app.settings.get().toApiJson(), A);
        r.put("/api/admin/settings", ctx -> ok("Settings saved", app.settings.update(ctx.user(), ctx.json()).toApiJson()), A);
        r.get("/api/admin/audit-logs", ctx -> app.audit.recent(ctx.queryInt("limit", 200), ctx.query("q")), A);
        r.get("/api/admin/export/{entity}", ctx -> new RawResponse("text/csv; charset=utf-8",
                app.importExport.export(ctx.user(), ctx.param("entity")), "campusmate-" + ctx.param("entity") + "-" + LocalDate.now() + ".csv"), A);
        r.post("/api/admin/import/students", ctx -> {
            JsonObject b = ctx.json();
            JsonObject res = app.importExport.importStudents(ctx.user(), b.getString("csv"), b.getBoolean("dryRun", false));
            return ok(res.getBoolean("dryRun", false) ? "File is valid: " + res.getInt("rows", 0) + " rows ready" : res.getInt("imported", 0) + " students imported", res);
        }, A);
        r.post("/api/admin/backup", ctx -> ok("Backup created", app.importExport.backupNow(ctx.user())), A);
        r.get("/api/admin/roles", ctx -> {
            List<JsonObject> roles = new ArrayList<>();
            for (Role role : Role.values()) {
                roles.add(JsonObject.of("role", role, "label", role.getLabel(), "permissions", role.getPermissions(),
                        "users", app.repos.users.countWhere(u -> u.getRole() == role)));
            }
            return roles;
        }, A);
        r.get("/api/admin/teacher-evaluations", ctx -> app.evaluations.summary(null), A);
        r.get("/api/admin/automation", ctx -> app.automation.status(), A);
        r.post("/api/admin/automation/run", ctx -> {
            JsonObject res = app.automation.runForAll(ctx.user());
            return ok("Auto-pilot created " + res.getInt("created", 0) + " item(s)", res);
        }, A);
    }

    /** Two courses in the same room at the same time. */
    private List<JsonObject> roomClashes(List<Course> list) {
        List<JsonObject> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            for (int j = i + 1; j < list.size(); j++) {
                Course a = list.get(i), b = list.get(j);
                a.getSlots().forEach(sa -> b.getSlots().forEach(sb -> {
                    if (sa.overlaps(sb) && sa.getRoom() != null && sa.getRoom().equalsIgnoreCase(sb.getRoom())) {
                        out.add(JsonObject.of("room", sa.getRoom(), "day", sa.getDay(), "courses", a.getCode() + " & " + b.getCode()));
                    }
                }));
            }
        }
        return out.stream().distinct().collect(Collectors.toList());
    }
}
