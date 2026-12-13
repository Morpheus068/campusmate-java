package com.campusmate.service;

import com.campusmate.json.JsonObject;
import com.campusmate.model.*;
import com.campusmate.model.enums.EnrollmentStatus;
import com.campusmate.model.enums.MarkStatus;
import com.campusmate.repository.Repositories;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Builds the three role dashboards and the global search. */
public class DashboardService {
    private final Repositories repos;
    private final CourseService courses;
    private final AttendanceService attendance;
    private final ExamService exams;
    private final AssignmentService assignments;
    private final ResultService results;
    private final AnnouncementService announcements;
    private final ReminderService reminders;
    private final NotificationService notifications;
    private final SettingsService settings;

    public DashboardService(Repositories repos, CourseService courses, AttendanceService attendance, ExamService exams,
                            AssignmentService assignments, ResultService results, AnnouncementService announcements,
                            ReminderService reminders, NotificationService notifications, SettingsService settings) {
        this.repos = repos;
        this.courses = courses;
        this.attendance = attendance;
        this.exams = exams;
        this.assignments = assignments;
        this.results = results;
        this.announcements = announcements;
        this.reminders = reminders;
        this.notifications = notifications;
        this.settings = settings;
    }

    public JsonObject profile(Student s) {
        JsonObject o = s.toApiJson();
        o.put("departmentName", repos.departments.findById(s.getDepartmentId()).map(Department::getName).orElse("-"));
        o.put("programName", repos.programs.findById(s.getProgramId()).map(Program::getName).orElse("-"));
        o.put("semesterName", Optional.ofNullable(courses.currentSemester()).map(Semester::getName).orElse("-"));
        return o;
    }

    public JsonObject student(Student s) {
        List<Course> enrolled = courses.enrolledCourses(s.getId());
        List<JsonObject> att = attendance.summaryForStudent(s);
        double credits = enrolled.stream().mapToDouble(Course::getCredits).sum();
        List<JsonObject> upcoming = exams.forStudent(s, true);
        List<JsonObject> pending = assignments.pendingForStudent(s);
        JsonObject transcript = results.transcript(s);
        List<JsonObject> todayClasses = courses.routine(enrolled).stream()
                .filter(r -> r.getString("day").equals(LocalDate.now().getDayOfWeek().name())).collect(Collectors.toList());
        return JsonObject.of(
                "profile", profile(s),
                "stats", JsonObject.of("courses", enrolled.size(), "credits", credits,
                        "attendance", attendance.overallPercent(s), "minAttendance", settings.get().getMinAttendancePercent(),
                        "upcomingExams", upcoming.size(), "pendingAssignments", pending.size(),
                        "cgpa", transcript.getDouble("cgpa", 0), "creditsEarned", transcript.getDouble("creditsEarned", 0)),
                "courses", courses.views(enrolled),
                "attendance", att.stream().map(a -> { JsonObject c = JsonObject.wrap(new LinkedHashMap<>(a.toMap())); c.remove("history"); return c; }).collect(Collectors.toList()),
                "upcomingExams", upcoming.stream().limit(5).collect(Collectors.toList()),
                "pendingAssignments", pending.stream().limit(5).collect(Collectors.toList()),
                "announcements", announcements.visibleTo(s, 4),
                "todayClasses", todayClasses,
                "reminders", reminders.listFor(s, false).stream().limit(5).collect(Collectors.toList()),
                "semesters", transcript.getArray("semesters"),
                "unreadNotifications", notifications.unreadCount(s.getId()));
    }

    public JsonObject teacher(Teacher t) {
        List<Course> mine = courses.coursesOfTeacher(t.getId());
        Set<String> ids = mine.stream().map(Course::getId).collect(Collectors.toSet());
        long studentCount = repos.enrollments.findWhere(e -> ids.contains(e.getCourseId()) && e.getStatus() == EnrollmentStatus.ENROLLED)
                .stream().map(Enrollment::getStudentId).distinct().count();
        long drafts = repos.marks.findWhere(m -> ids.contains(m.getCourseId()) && m.getStatus() == MarkStatus.DRAFT)
                .stream().map(Mark::groupKey).distinct().count();
        List<JsonObject> upcoming = exams.forTeacher(t).stream().filter(e -> e.getBoolean("upcoming", false)).collect(Collectors.toList());
        List<JsonObject> todayClasses = courses.routine(mine).stream()
                .filter(r -> r.getString("day").equals(LocalDate.now().getDayOfWeek().name())).collect(Collectors.toList());
        return JsonObject.of(
                "stats", JsonObject.of("courses", mine.size(), "students", studentCount, "upcomingExams", upcoming.size(),
                        "draftAssessments", drafts, "lowAttendance", attendance.lowAttendance(mine).size()),
                "courses", courses.views(mine),
                "todayClasses", todayClasses,
                "upcomingExams", upcoming.stream().limit(5).collect(Collectors.toList()),
                "lowAttendance", attendance.lowAttendance(mine).stream().limit(8).collect(Collectors.toList()),
                "assignments", assignments.forTeacher(t).stream().filter(a -> !a.getBoolean("overdue", false)).limit(5).collect(Collectors.toList()),
                "announcements", announcements.visibleTo(t, 4),
                "unreadNotifications", notifications.unreadCount(t.getId()));
    }

    public JsonObject admin(Admin a) {
        Semester cur = courses.currentSemester();
        long students = repos.users.findStudents().size();
        long teachers = repos.users.findTeachers().size();
        long courseCount = repos.courses.countWhere(c -> cur == null || cur.getId().equals(c.getSemesterId()));
        long pendingEnroll = repos.enrollments.countWhere(e -> e.getStatus() == EnrollmentStatus.PENDING_APPROVAL);
        long submittedMarks = repos.marks.findWhere(m -> m.getStatus() == MarkStatus.SUBMITTED).stream().map(Mark::groupKey).distinct().count();
        long approvedMarks = repos.marks.findWhere(m -> m.getStatus() == MarkStatus.APPROVED).stream().map(Mark::groupKey).distinct().count();
        Map<String, Long> byDept = new LinkedHashMap<>();
        for (Department d : repos.departments.findAll()) {
            byDept.put(d.getCode(), repos.users.findStudents().stream().filter(s -> d.getId().equals(s.getDepartmentId())).count());
        }
        List<Course> currentCourses = repos.courses.findWhere(c -> cur != null && cur.getId().equals(c.getSemesterId()));
        List<JsonObject> fill = courses.views(currentCourses).stream()
                .map(c -> JsonObject.of("code", c.getString("code"), "enrolled", c.getInt("enrolledCount", 0), "capacity", c.getInt("capacity", 0)))
                .collect(Collectors.toList());
        return JsonObject.of(
                "stats", JsonObject.of("students", students, "teachers", teachers, "courses", courseCount,
                        "pendingEnrollments", pendingEnroll, "marksAwaitingApproval", submittedMarks, "marksReadyToPublish", approvedMarks,
                        "departments", repos.departments.count(), "lowAttendance", attendance.lowAttendance(currentCourses).size()),
                "semester", cur == null ? null : cur.toApiJson(),
                "studentsByDepartment", byDept,
                "courseFill", fill,
                "recentAudit", repos.auditLogs.findAll().stream().sorted(Comparator.comparing(AuditLog::getCreatedAt).reversed())
                        .limit(8).map(AuditLog::toApiJson).collect(Collectors.toList()),
                "announcements", announcements.visibleTo(a, 4),
                "unreadNotifications", notifications.unreadCount(a.getId()));
    }

    /** Topbar search. Students/teachers search courses; admins also search people. */
    public List<JsonObject> search(User user, String q) {
        String query = q == null ? "" : q.trim().toLowerCase();
        List<JsonObject> out = new ArrayList<>();
        if (query.length() < 2) return out;
        String base = "#/" + user.getRole().name().toLowerCase();
        for (JsonObject c : courses.catalogue(query, null, null)) {
            out.add(JsonObject.of("type", "Course", "title", c.getString("code") + " · " + c.getString("title"),
                    "subtitle", c.getString("teacherName"), "link", user instanceof Admin ? base + "/courses" : base + "/courses?q=" + c.getString("code")));
        }
        if (user instanceof Admin) {
            for (User u : repos.users.findWhere(u -> (u.getFullName() + " " + u.getCode() + " " + u.getUsername()).toLowerCase().contains(query))) {
                out.add(JsonObject.of("type", u.getRole().getLabel(), "title", u.getFullName(), "subtitle", u.getCode(),
                        "link", u instanceof Teacher ? "#/admin/teachers" : "#/admin/students"));
            }
        }
        return out.stream().limit(12).collect(Collectors.toList());
    }
}
