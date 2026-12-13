package com.campusmate.ai.tools;

import com.campusmate.AppContext;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Announcement;
import com.campusmate.model.Course;
import com.campusmate.model.Enrollment;
import com.campusmate.model.enums.AnnouncementScope;
import com.campusmate.model.enums.Role;
import java.util.ArrayList;
import java.util.List;

import static com.campusmate.ai.tools.Schema.*;
import static com.campusmate.ai.tools.ToolSupport.*;

/** Tools for administrators: overview, approvals and campus-wide automation. */
public class AdminToolkit implements Toolkit {
    private final AppContext app;

    public AdminToolkit(AppContext app) { this.app = app; }

    @Override public Role role() { return Role.ADMIN; }

    @Override
    public List<AITool> tools() {
        List<AITool> t = new ArrayList<>();

        t.add(new FunctionTool("get_system_overview", "Key numbers: students, teachers, courses, pending enrollments, marks awaiting approval, low attendance.",
                none(), false, a -> "Checked system overview", (u, a) -> app.dashboard.admin((com.campusmate.model.Admin) u).getObject("stats")));

        t.add(new FunctionTool("list_pending_enrollments", "Enrollment requests waiting for approval.",
                none(), false, a -> "Checked pending enrollments", (u, a) ->
                pickAll(app.enrollments.adminList("PENDING_APPROVAL"), "id", "studentName", "studentCode", "courseCode", "courseTitle", "credits", "createdAt")));

        t.add(new FunctionTool("decide_enrollment", "Approve or reject one pending enrollment request. Confirm with the admin first.",
                object("enrollment_id", string("Enrollment id"), "approve", bool("true = approve, false = reject"), "note", string("Optional note to the student"))
                        .required("enrollment_id", "approve").build(), true,
                a -> (a.getBoolean("approve", false) ? "Approved" : "Rejected") + " enrollment " + a.getString("enrollment_id", ""), (u, a) -> {
                    Enrollment e = app.enrollments.decide(u, a.getString("enrollment_id"), a.getBoolean("approve", false), a.getString("note"));
                    Course c = app.courses.require(e.getCourseId());
                    return JsonObject.of("status", e.getStatus(), "course", c.getCode());
                }));

        t.add(new FunctionTool("list_marks_queue", "Assessments waiting for approval (SUBMITTED) or ready to publish (APPROVED).",
                none(), false, a -> "Checked marks queue", (u, a) -> JsonObject.of(
                "submitted", pickAll(app.marks.adminQueue("SUBMITTED"), "courseCode", "component", "title", "count", "average", "enteredBy"),
                "approved", pickAll(app.marks.adminQueue("APPROVED"), "courseCode", "component", "title", "count", "average"))));

        t.add(new FunctionTool("find_students", "Search students by name or ID.",
                object("query", string("Name, student ID or email")).required("query").build(), false,
                a -> "Searched students", (u, a) -> pickAll(app.userAdmin.students(a.getString("query")), "id", "studentId", "fullName", "email", "departmentCode", "batch", "section", "active")));

        t.add(new FunctionTool("get_low_attendance_report", "All students below minimum attendance this semester.",
                none(), false, a -> "Checked low attendance", (u, a) -> {
                    List<Course> current = new ArrayList<>();
                    var sem = app.courses.currentSemester();
                    for (Course c : app.repos.courses.findAll()) if (sem != null && sem.getId().equals(c.getSemesterId())) current.add(c);
                    return app.attendance.lowAttendance(current);
                }));

        t.add(new FunctionTool("post_announcement", "Publish a university-wide or department announcement. Confirm the text first.",
                object("title", string("Title"), "body", string("Text"), "scope", enumOf("Audience", new Object[]{AnnouncementScope.UNIVERSITY, AnnouncementScope.DEPARTMENT}),
                        "department_id", string("Department id when scope is DEPARTMENT"), "important", bool("Important?")).required("title", "body").build(), true,
                a -> "Posted announcement: " + a.getString("title", ""), (u, a) -> {
                    Announcement an = app.announcements.create(u, JsonObject.of("title", a.getString("title"), "body", a.getString("body"),
                            "scope", a.getString("scope", "UNIVERSITY"), "targetId", a.getString("department_id"), "important", a.getBoolean("important", false)));
                    return pick(an.toApiJson(), "id", "title", "scope");
                }));

        t.add(new FunctionTool("run_automations_for_all", "Run the auto-pilot rules for every student now (exam/assignment reminders and attendance warnings).",
                none(), true, a -> "Ran auto-pilot for all students", (u, a) -> app.automation.runForAll(u)));

        return t;
    }
}
