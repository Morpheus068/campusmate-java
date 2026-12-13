package com.campusmate.ai.tools;

import com.campusmate.AppContext;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Announcement;
import com.campusmate.model.Assignment;
import com.campusmate.model.Examination;
import com.campusmate.model.Reminder;
import com.campusmate.model.Teacher;
import com.campusmate.model.enums.AnnouncementScope;
import com.campusmate.model.enums.ExamType;
import com.campusmate.model.enums.ReminderCategory;
import com.campusmate.model.enums.ReminderSource;
import com.campusmate.model.enums.Role;
import java.util.ArrayList;
import java.util.List;

import static com.campusmate.ai.tools.Schema.*;
import static com.campusmate.ai.tools.ToolSupport.*;

/** Tools for teachers: read their courses and automate routine teaching work. */
public class TeacherToolkit implements Toolkit {
    private final AppContext app;

    public TeacherToolkit(AppContext app) { this.app = app; }

    @Override public Role role() { return Role.TEACHER; }

    @Override
    public List<AITool> tools() {
        List<AITool> t = new ArrayList<>();

        t.add(new FunctionTool("get_my_courses", "Courses the teacher teaches this semester with ids, student counts and schedule.",
                none(), false, a -> "Checked your courses", (u, a) ->
                pickAll(app.courses.views(app.courses.coursesOfTeacher(u.getId())), "id", "code", "title", "credits", "enrolledCount", "scheduleText", "rooms")));

        t.add(new FunctionTool("get_course_students", "List students enrolled in one of the teacher's courses.",
                object("course_id", string("Course id")).required("course_id").build(), false,
                a -> "Checked student list", (u, a) -> {
                    app.courses.requireManageable(u, a.getString("course_id"));
                    List<JsonObject> out = new ArrayList<>();
                    app.courses.studentsOf(a.getString("course_id")).forEach(s -> out.add(JsonObject.of("studentId", s.getStudentId(), "name", s.getFullName())));
                    return out;
                }));

        t.add(new FunctionTool("get_attendance_report", "Attendance percentage of every student in one course.",
                object("course_id", string("Course id")).required("course_id").build(), false,
                a -> "Checked attendance report", (u, a) ->
                pickAll(app.attendance.courseReport(u, a.getString("course_id")).getObjectList("students"), "code", "name", "total", "percent", "belowMinimum")));

        t.add(new FunctionTool("get_low_attendance_students", "Students below the minimum attendance in any of the teacher's courses.",
                none(), false, a -> "Checked low attendance", (u, a) ->
                app.attendance.lowAttendance(app.courses.coursesOfTeacher(u.getId()))));

        t.add(new FunctionTool("get_course_performance", "Marks and attendance overview for a course, including at-risk students.",
                object("course_id", string("Course id")).required("course_id").build(), false,
                a -> "Checked course performance", (u, a) ->
                app.marks.performance(u, a.getString("course_id"), app.attendance).getObjectList("students")));

        t.add(new FunctionTool("get_my_exams_and_assignments", "Exams and assignments of the teacher's courses.",
                none(), false, a -> "Checked exams & assignments", (u, a) -> JsonObject.of(
                "exams", pickAll(app.exams.forTeacher((Teacher) u), "id", "courseCode", "type", "title", "date", "startTime", "venue", "daysLeft"),
                "assignments", pickAll(app.assignments.forTeacher((Teacher) u), "id", "courseCode", "title", "deadline", "submittedCount", "studentCount"))));

        t.add(new FunctionTool("post_course_announcement",
                "Publish an announcement to the students of one of the teacher's courses. Confirm the text with the teacher before posting.",
                object("course_id", string("Course id"), "title", string("Title"), "body", string("Full announcement text"),
                        "important", bool("Mark as important")).required("course_id", "title", "body").build(), true,
                a -> "Posted announcement: " + a.getString("title", ""), (u, a) -> {
                    Announcement an = app.announcements.create(u, JsonObject.of("title", a.getString("title"), "body", a.getString("body"),
                            "scope", AnnouncementScope.COURSE.name(), "targetId", a.getString("course_id"), "important", a.getBoolean("important", false)));
                    return pick(an.toApiJson(), "id", "title");
                }));

        t.add(new FunctionTool("create_assignment",
                "Create and publish an assignment for one of the teacher's courses. Students are notified automatically.",
                object("course_id", string("Course id"), "title", string("Title"), "description", string("Instructions for students"),
                        "deadline", string("YYYY-MM-DDTHH:mm"), "total_marks", number("Total marks")).required("course_id", "title", "deadline", "total_marks").build(), true,
                a -> "Created assignment: " + a.getString("title", ""), (u, a) -> {
                    Assignment as = app.assignments.save(u, null, JsonObject.of("courseId", a.getString("course_id"), "title", a.getString("title"),
                            "description", a.getString("description", ""), "deadline", dateTime(a, "deadline").toString(),
                            "totalMarks", a.getDouble("total_marks", 10)));
                    return pick(as.toApiJson(), "id", "title", "deadline");
                }));

        t.add(new FunctionTool("schedule_exam",
                "Schedule and publish an exam for one of the teacher's courses. Students are notified automatically.",
                object("course_id", string("Course id"), "type", enumOf("Exam type", ExamType.values()), "title", string("Exam title"),
                        "date", string("YYYY-MM-DD"), "start_time", string("HH:mm"), "end_time", string("HH:mm"),
                        "venue", string("Room"), "total_marks", number("Total marks"), "instructions", string("Syllabus / rules"))
                        .required("course_id", "type", "title", "date", "start_time", "end_time", "venue", "total_marks").build(), true,
                a -> "Scheduled exam: " + a.getString("title", ""), (u, a) -> {
                    Examination e = app.exams.save(u, null, JsonObject.of("courseId", a.getString("course_id"), "type", a.getString("type"),
                            "title", a.getString("title"), "date", a.getString("date"), "startTime", a.getString("start_time"),
                            "endTime", a.getString("end_time"), "venue", a.getString("venue"), "totalMarks", a.getDouble("total_marks", 10),
                            "instructions", a.getString("instructions", ""), "published", true));
                    return pick(e.toApiJson(), "id", "title", "date", "startTime");
                }));

        t.add(new FunctionTool("create_reminder", "Create a personal reminder for the teacher. due_at format YYYY-MM-DDTHH:mm.",
                object("title", string("Title"), "due_at", string("YYYY-MM-DDTHH:mm"), "notes", string("Details"))
                        .required("title", "due_at").build(), true,
                a -> "Created reminder: " + a.getString("title", ""), (u, a) -> {
                    Reminder r = app.reminders.create(u, JsonObject.of("title", a.getString("title"), "notes", a.getString("notes", ""),
                            "category", ReminderCategory.PERSONAL.name(), "dueAt", dateTime(a, "due_at").toString()), ReminderSource.AI);
                    return pick(r.toApiJson(), "id", "title", "dueAt");
                }));
        return t;
    }
}
