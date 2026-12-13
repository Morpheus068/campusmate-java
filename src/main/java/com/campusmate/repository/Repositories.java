package com.campusmate.repository;

import com.campusmate.model.*;
import com.campusmate.storage.JsonFileStorage;
import java.util.ArrayList;
import java.util.List;

/**
 * Holds one repository per data file (composition).
 * A single place that lists every JSON file the application uses.
 */
public class Repositories {

    public final UserRepository users;
    public final JsonRepository<Department> departments;
    public final JsonRepository<Program> programs;
    public final JsonRepository<Semester> semesters;
    public final JsonRepository<Course> courses;
    public final JsonRepository<Enrollment> enrollments;
    public final JsonRepository<Examination> examinations;
    public final JsonRepository<Assignment> assignments;
    public final JsonRepository<AssignmentProgress> assignmentProgress;
    public final JsonRepository<AttendanceSession> attendance;
    public final JsonRepository<Mark> marks;
    public final JsonRepository<CourseResult> results;
    public final JsonRepository<Announcement> announcements;
    public final JsonRepository<Notification> notifications;
    public final JsonRepository<Reminder> reminders;
    public final JsonRepository<TeacherEvaluation> teacherEvaluations;
    public final JsonRepository<CgpaPlan> cgpaPlans;
    public final JsonRepository<AIConversation> aiConversations;
    public final JsonRepository<AIUsage> aiUsage;
    public final JsonRepository<AuditLog> auditLogs;
    public final JsonRepository<SystemSettings> settings;

    private final List<JsonRepository<?>> all = new ArrayList<>();

    public Repositories(JsonFileStorage s) {
        users = add(new UserRepository(s));
        departments = add(new JsonRepository<>(s, "departments.json", r -> new Department()));
        programs = add(new JsonRepository<>(s, "programs.json", r -> new Program()));
        semesters = add(new JsonRepository<>(s, "semesters.json", r -> new Semester()));
        courses = add(new JsonRepository<>(s, "courses.json", r -> new Course()));
        enrollments = add(new JsonRepository<>(s, "enrollments.json", r -> new Enrollment()));
        examinations = add(new JsonRepository<>(s, "examinations.json", r -> new Examination()));
        assignments = add(new JsonRepository<>(s, "assignments.json", r -> new Assignment()));
        assignmentProgress = add(new JsonRepository<>(s, "assignment-progress.json", r -> new AssignmentProgress()));
        attendance = add(new JsonRepository<>(s, "attendance-sessions.json", r -> new AttendanceSession()));
        marks = add(new JsonRepository<>(s, "marks.json", r -> new Mark()));
        results = add(new JsonRepository<>(s, "results.json", r -> new CourseResult()));
        announcements = add(new JsonRepository<>(s, "announcements.json", r -> new Announcement()));
        notifications = add(new JsonRepository<>(s, "notifications.json", r -> new Notification()));
        reminders = add(new JsonRepository<>(s, "reminders.json", r -> new Reminder()));
        teacherEvaluations = add(new JsonRepository<>(s, "teacher-evaluations.json", r -> new TeacherEvaluation()));
        cgpaPlans = add(new JsonRepository<>(s, "cgpa-plans.json", r -> new CgpaPlan()));
        aiConversations = add(new JsonRepository<>(s, "ai-conversations.json", r -> new AIConversation()));
        aiUsage = add(new JsonRepository<>(s, "ai-usage.json", r -> new AIUsage()));
        auditLogs = add(new JsonRepository<>(s, "audit-logs.json", r -> new AuditLog()));
        settings = add(new JsonRepository<>(s, "settings.json", r -> new SystemSettings()));
    }

    private <R extends JsonRepository<?>> R add(R repo) {
        all.add(repo);
        return repo;
    }

    public List<String> fileNames() {
        List<String> names = new ArrayList<>();
        for (JsonRepository<?> r : all) names.add(r.getFileName());
        return names;
    }
}
