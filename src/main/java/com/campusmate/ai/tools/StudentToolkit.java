package com.campusmate.ai.tools;

import com.campusmate.AppContext;
import com.campusmate.exception.ValidationException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Course;
import com.campusmate.model.Enrollment;
import com.campusmate.model.Reminder;
import com.campusmate.model.Student;
import com.campusmate.model.enums.AssignmentStatus;
import com.campusmate.model.enums.ReminderCategory;
import com.campusmate.model.enums.ReminderSource;
import com.campusmate.model.enums.Role;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static com.campusmate.ai.tools.Schema.*;
import static com.campusmate.ai.tools.ToolSupport.*;

/** Tools that let CampusMate AI read a student's own data and act on their behalf. */
public class StudentToolkit implements Toolkit {
    private final AppContext app;

    public StudentToolkit(AppContext app) { this.app = app; }

    @Override public Role role() { return Role.STUDENT; }

    @Override
    public List<AITool> tools() {
        List<AITool> t = new ArrayList<>();

        t.add(new FunctionTool("get_my_profile_and_courses",
                "Get the student's profile (name, ID, department, semester) and currently enrolled courses with teachers, credits and weekly schedule.",
                none(), false, a -> "Checked your courses", (u, a) -> {
                    Student s = (Student) u;
                    return JsonObject.of("profile", pick(app.dashboard.profile(s), "fullName", "studentId", "departmentName", "programName", "semesterName", "batch", "section"),
                            "courses", pickAll(app.courses.views(app.courses.enrolledCourses(s.getId())), "id", "code", "title", "credits", "teacherName", "scheduleText", "rooms", "description"));
                }));

        t.add(new FunctionTool("get_class_routine", "Get the student's weekly class routine (day, time, room, course).",
                none(), false, a -> "Checked your routine", (u, a) ->
                pickAll(app.courses.routine(app.courses.enrolledCourses(u.getId())), "day", "start", "end", "code", "title", "room", "teacherName")));

        t.add(new FunctionTool("get_upcoming_exams", "List the student's published upcoming exams (date, time, venue, syllabus/instructions, days left).",
                object("days_ahead", integer("Only exams within this many days. Default 60.")).build(), false,
                a -> "Checked your exams", (u, a) -> {
                    int days = a.getInt("days_ahead", 60);
                    return pickAll(app.exams.forStudent((Student) u, true).stream().filter(e -> e.getInt("daysLeft", 0) <= days).collect(Collectors.toList()),
                            "id", "courseCode", "courseTitle", "type", "title", "date", "startTime", "endTime", "venue", "totalMarks", "instructions", "daysLeft");
                }));

        t.add(new FunctionTool("get_assignments", "List the student's assignments with deadline, description, marks and the student's progress status.",
                object("only_pending", bool("true = only assignments not yet submitted/completed")).build(), false,
                a -> "Checked your assignments", (u, a) -> {
                    Student s = (Student) u;
                    List<JsonObject> list = a.getBoolean("only_pending", false) ? app.assignments.pendingForStudent(s) : app.assignments.forStudent(s);
                    return pickAll(list, "id", "courseCode", "title", "description", "deadline", "totalMarks", "progress", "overdue", "hoursLeft", "marksObtained");
                }));

        t.add(new FunctionTool("get_attendance_summary", "Attendance per enrolled course: totals, percentage, minimum required and classes needed to recover.",
                none(), false, a -> "Checked your attendance", (u, a) ->
                pickAll(app.attendance.summaryForStudent((Student) u), "code", "title", "total", "present", "late", "absent", "excused", "percent", "minimum", "belowMinimum", "classesNeeded")));

        t.add(new FunctionTool("get_results", "Official published results: CGPA, GPA per semester, course grades, and published marks of current courses.",
                none(), false, a -> "Checked your results", (u, a) -> {
                    Student s = (Student) u;
                    JsonObject tr = app.results.transcript(s);
                    List<JsonObject> sems = new ArrayList<>();
                    for (JsonObject sem : tr.getObjectList("semesters")) {
                        sems.add(JsonObject.of("semester", sem.getString("semesterName"), "gpa", sem.get("gpa"),
                                "courses", pickAll(sem.getObjectList("courses"), "courseCode", "courseTitle", "credits", "gradeLetter", "gradePoint")));
                    }
                    return JsonObject.of("cgpa", tr.get("cgpa"), "creditsEarned", tr.get("creditsEarned"), "semesters", sems,
                            "currentCourseMarks", app.marks.publishedForStudent(s));
                }));

        t.add(new FunctionTool("get_reminders", "List the student's active (not completed) reminders.",
                none(), false, a -> "Checked your reminders", (u, a) ->
                pickAll(app.reminders.listFor(u, false), "id", "title", "category", "dueAt", "notes", "source")));

        t.add(new FunctionTool("create_reminder",
                "Create ONE personal reminder for the student. Use for single tasks. due_at must be in the future, format YYYY-MM-DDTHH:mm (local time).",
                object("title", string("Short reminder title"), "due_at", string("YYYY-MM-DDTHH:mm"),
                        "category", enumOf("Reminder category", ReminderCategory.values()), "notes", string("Optional details"))
                        .required("title", "due_at").build(), true,
                a -> "Created reminder: " + a.getString("title", ""), (u, a) -> {
                    Reminder r = app.reminders.create(u, JsonObject.of("title", a.getString("title"), "notes", a.getString("notes", ""),
                            "category", a.getString("category", "PERSONAL"), "dueAt", dateTime(a, "due_at").toString()), ReminderSource.AI);
                    return pick(r.toApiJson(), "id", "title", "dueAt", "category");
                }));

        t.add(new FunctionTool("create_study_plan",
                "Save a multi-step study plan as several reminders at once (max 20 sessions). Use this when the student asks to plan their study / week / exam preparation.",
                object("sessions", arrayOf("Study sessions", object(
                        "title", string("What to study, e.g. 'DS: revise binary trees'"),
                        "due_at", string("Start time YYYY-MM-DDTHH:mm"),
                        "notes", string("Details: topics, duration, resources"),
                        "category", enumOf("Category", ReminderCategory.values())).required("title", "due_at").build()))
                        .required("sessions").build(), true,
                a -> "Saved study plan (" + a.getArray("sessions").size() + " sessions)", (u, a) -> {
                    List<JsonObject> sessions = a.getObjectList("sessions");
                    if (sessions.isEmpty()) throw new ValidationException("sessions is empty");
                    if (sessions.size() > 20) throw new ValidationException("At most 20 sessions per plan");
                    List<JsonObject> created = new ArrayList<>();
                    for (JsonObject s : sessions) {
                        Reminder r = app.reminders.create(u, JsonObject.of("title", s.getString("title"), "notes", s.getString("notes", ""),
                                "category", s.getString("category", "PERSONAL"), "dueAt", dateTime(s, "due_at").toString()), ReminderSource.AI);
                        created.add(pick(r.toApiJson(), "id", "title", "dueAt"));
                    }
                    return JsonObject.of("created", created.size(), "reminders", created);
                }));

        t.add(new FunctionTool("complete_reminder", "Mark one of the student's reminders as done (or undo).",
                object("reminder_id", string("Reminder id from get_reminders")).required("reminder_id").build(), true,
                a -> "Toggled reminder " + a.getString("reminder_id", ""), (u, a) ->
                pick(app.reminders.toggle(u, a.getString("reminder_id")).toApiJson(), "id", "title", "completed")));

        t.add(new FunctionTool("update_assignment_progress",
                "Update the student's own progress on an assignment to NOT_STARTED, IN_PROGRESS or COMPLETED. (Final submission must be done by the student on the Assignments page.)",
                object("assignment_id", string("Assignment id from get_assignments"),
                        "status", enumOf("New status", new Object[]{AssignmentStatus.NOT_STARTED, AssignmentStatus.IN_PROGRESS, AssignmentStatus.COMPLETED}))
                        .required("assignment_id", "status").build(), true,
                a -> "Marked assignment as " + a.getString("status", "").replace('_', ' ').toLowerCase(), (u, a) -> {
                    String status = a.getString("status", "");
                    if (status.equals("SUBMITTED")) throw new ValidationException("Submission must be done by the student on the Assignments page");
                    return pick(app.assignments.updateProgress((Student) u, a.getString("assignment_id"), JsonObject.of("status", status)).toApiJson(),
                            "assignmentId", "status");
                }));

        t.add(new FunctionTool("get_announcements", "Latest announcements visible to the student.",
                none(), false, a -> "Read announcements", (u, a) ->
                pickAll(app.announcements.visibleTo(u, 8), "title", "body", "targetLabel", "authorName", "createdAt", "important")));

        t.add(new FunctionTool("search_course_catalogue", "Search courses offered this semester and see if the student is allowed to take them (eligibility problems list).",
                object("query", string("Course code or words in the title")).build(), false,
                a -> "Searched courses", (u, a) -> {
                    Student s = (Student) u;
                    List<JsonObject> out = new ArrayList<>();
                    for (JsonObject c : app.courses.catalogue(a.getString("query", ""), null, null)) {
                        Course course = app.courses.require(c.getString("id"));
                        JsonObject o = pick(c, "id", "code", "title", "credits", "teacherName", "scheduleText", "seatsLeft", "policy", "prerequisites");
                        o.put("eligibilityProblems", app.enrollments.check(s, course, false));
                        out.add(o);
                        if (out.size() >= 12) break;
                    }
                    return out;
                }));

        t.add(new FunctionTool("request_enrollment",
                "Request enrollment in a course for the student. ONLY call this after the student clearly confirmed they want this exact course.",
                object("course_id", string("Course id from search_course_catalogue")).required("course_id").build(), true,
                a -> "Requested enrollment", (u, a) -> {
                    Enrollment e = app.enrollments.request((Student) u, a.getString("course_id"));
                    Course c = app.courses.require(e.getCourseId());
                    return JsonObject.of("course", c.getCode() + " " + c.getTitle(), "status", e.getStatus());
                }));

        t.add(new FunctionTool("simulate_cgpa",
                "What-if calculator: projected GPA/CGPA if the student gets the given grades. Grades use the UGC scale (A+, A, A-, B+, B, B-, C+, C, D, F). Does not change official results.",
                object("entries", arrayOf("Planned courses", object("title", string("Course"), "credits", number("Credit hours"),
                        "grade", string("Expected letter grade")).required("credits", "grade").build()),
                        "target_cgpa", number("Optional target CGPA")).required("entries").build(), false,
                a -> "Calculated CGPA scenario", (u, a) -> {
                    JsonObject body = JsonObject.of("entries", a.getArray("entries"));
                    if (a.has("target_cgpa")) body.put("targetCgpa", a.get("target_cgpa"));
                    return app.planner.simulate((Student) u, body);
                }));

        t.add(new FunctionTool("run_my_automations",
                "Run CampusMate auto-pilot for this student now: adds reminders for upcoming exams and assignment deadlines and checks attendance warnings.",
                none(), true, a -> "Ran auto-pilot", (u, a) -> app.automation.runFor((Student) u)));

        return t;
    }
}
