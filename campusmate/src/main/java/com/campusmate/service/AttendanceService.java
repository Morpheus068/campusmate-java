package com.campusmate.service;

import com.campusmate.exception.ValidationException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.*;
import com.campusmate.model.enums.AttendanceStatus;
import com.campusmate.model.enums.NotificationType;
import com.campusmate.repository.Repositories;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Records attendance and calculates percentages. */
public class AttendanceService {
    private final Repositories repos;
    private final CourseService courses;
    private final SettingsService settings;
    private final NotificationService notifications;
    private final AuditService audit;

    public AttendanceService(Repositories repos, CourseService courses, SettingsService settings,
                             NotificationService notifications, AuditService audit) {
        this.repos = repos;
        this.courses = courses;
        this.settings = settings;
        this.notifications = notifications;
        this.audit = audit;
    }

    /** Counts for one student in one course. Late counts as present; excused classes are not counted. */
    public static final class Tally {
        int total, present, late, absent, excused;

        void add(AttendanceStatus s) {
            total++;
            switch (s) {
                case PRESENT: present++; break;
                case LATE: late++; break;
                case EXCUSED: excused++; break;
                default: absent++;
            }
        }

        double percent() {
            int counted = total - excused;
            return counted <= 0 ? 100.0 : Math.round((present + late) * 1000.0 / counted) / 10.0;
        }
    }

    public Tally tally(String studentId, String courseId) {
        Tally t = new Tally();
        for (AttendanceSession s : repos.attendance.findWhere(a -> courseId.equals(a.getCourseId()))) {
            AttendanceStatus st = s.getRecords().get(studentId);
            if (st != null) t.add(st);
        }
        return t;
    }

    public List<JsonObject> summaryForStudent(Student student) {
        double min = settings.get().getMinAttendancePercent();
        List<JsonObject> out = new ArrayList<>();
        List<AttendanceSession> all = repos.attendance.findAll();
        for (Course c : courses.enrolledCourses(student.getId())) {
            Tally t = new Tally();
            List<JsonObject> history = new ArrayList<>();
            all.stream().filter(a -> c.getId().equals(a.getCourseId())).sorted(Comparator.comparing(AttendanceSession::getDate).reversed())
                    .forEach(a -> {
                        AttendanceStatus st = a.getRecords().get(student.getId());
                        if (st != null) {
                            t.add(st);
                            history.add(JsonObject.of("date", a.getDate(), "status", st, "topic", a.getTopic()));
                        }
                    });
            double pct = t.percent();
            int counted = t.total - t.excused;
            // how many more classes must be attended in a row to reach the minimum
            int needed = 0;
            if (pct < min && min < 100) {
                double attended = t.present + t.late;
                needed = (int) Math.ceil((min / 100.0 * counted - attended) / (1 - min / 100.0));
            }
            out.add(JsonObject.of("courseId", c.getId(), "code", c.getCode(), "title", c.getTitle(),
                    "total", t.total, "present", t.present, "late", t.late, "absent", t.absent, "excused", t.excused,
                    "percent", pct, "minimum", min, "belowMinimum", pct < min, "classesNeeded", Math.max(0, needed),
                    "history", history));
        }
        out.sort(Comparator.comparing(o -> o.getString("code")));
        return out;
    }

    public double overallPercent(Student student) {
        List<JsonObject> s = summaryForStudent(student);
        int attended = 0, counted = 0;
        for (JsonObject o : s) {
            attended += o.getInt("present", 0) + o.getInt("late", 0);
            counted += o.getInt("total", 0) - o.getInt("excused", 0);
        }
        return counted == 0 ? 100.0 : Math.round(attended * 1000.0 / counted) / 10.0;
    }

    /** Teacher view: sessions of a course plus each student's percentage. */
    public JsonObject courseReport(User user, String courseId) {
        Course c = courses.requireManageable(user, courseId);
        double min = settings.get().getMinAttendancePercent();
        List<AttendanceSession> sessions = repos.attendance.findWhere(a -> courseId.equals(a.getCourseId()));
        sessions.sort(Comparator.comparing(AttendanceSession::getDate).reversed());
        List<JsonObject> students = new ArrayList<>();
        for (Student s : courses.studentsOf(courseId)) {
            Tally t = new Tally();
            for (AttendanceSession a : sessions) { AttendanceStatus st = a.getRecords().get(s.getId()); if (st != null) t.add(st); }
            students.add(JsonObject.of("studentId", s.getId(), "code", s.getStudentId(), "name", s.getFullName(),
                    "total", t.total, "present", t.present, "late", t.late, "absent", t.absent, "excused", t.excused,
                    "percent", t.percent(), "belowMinimum", t.percent() < min));
        }
        List<JsonObject> sessionViews = sessions.stream().map(a -> {
            long present = a.getRecords().values().stream().filter(x -> x == AttendanceStatus.PRESENT || x == AttendanceStatus.LATE).count();
            return JsonObject.of("id", a.getId(), "date", a.getDate(), "topic", a.getTopic(), "records", a.getRecords(),
                    "present", present, "total", a.getRecords().size());
        }).collect(Collectors.toList());
        return JsonObject.of("course", courses.view(c), "minimum", min, "students", students, "sessions", sessionViews);
    }

    /** Creates or replaces the attendance of one class (one course + date). */
    public AttendanceSession record(User user, JsonObject body) {
        String courseId = body.getString("courseId");
        if (courseId == null) throw new ValidationException("courseId is required");
        Course c = courses.requireManageable(user, courseId);
        LocalDate date;
        try { date = body.getDate("date"); } catch (RuntimeException e) { throw new ValidationException("date must be YYYY-MM-DD"); }
        if (date == null) throw new ValidationException("date is required");
        if (date.isAfter(LocalDate.now())) throw new ValidationException("Attendance cannot be recorded for a future date");
        Set<String> enrolled = courses.studentsOf(courseId).stream().map(Student::getId).collect(Collectors.toSet());
        JsonObject records = body.getObject("records");
        Map<String, AttendanceStatus> map = new LinkedHashMap<>();
        for (String studentId : records.keys()) {
            if (!enrolled.contains(studentId)) throw new ValidationException("Student " + studentId + " is not enrolled in " + c.getCode());
            AttendanceStatus st = records.getEnum(studentId, AttendanceStatus.class, null);
            if (st == null) throw new ValidationException("Invalid status for " + studentId);
            map.put(studentId, st);
        }
        if (map.isEmpty()) throw new ValidationException("No attendance records were sent");
        AttendanceSession session = repos.attendance.findFirst(a -> courseId.equals(a.getCourseId()) && date.equals(a.getDate()))
                .orElseGet(AttendanceSession::new);
        session.setCourseId(courseId);
        session.setDate(date);
        session.setTopic(body.getString("topic", session.getTopic() == null ? "" : session.getTopic()));
        session.setTakenBy(user.getId());
        session.setRecords(map);
        repos.attendance.save(session);
        audit.log(user, "ATTENDANCE_RECORDED", "Attendance", session.getId(), c.getCode() + " " + date + " (" + map.size() + " students)");
        warnLowAttendance(c, map.keySet());
        return session;
    }

    private void warnLowAttendance(Course c, Collection<String> studentIds) {
        double min = settings.get().getMinAttendancePercent();
        for (String sid : studentIds) {
            Tally t = tally(sid, c.getId());
            if (t.total >= 4 && t.percent() < min) {
                notifications.notifyOnce(sid, NotificationType.ATTENDANCE_WARNING, "Low attendance in " + c.getCode(),
                        "Your attendance is " + t.percent() + "%, below the required " + min + "%.", "#/student/attendance",
                        "att-warn:" + c.getId() + ":" + LocalDate.now().withDayOfMonth(1) + ":" + (int) (t.percent() / 5));
            }
        }
    }

    /** Students below the minimum in the given courses (used by teacher dashboard, automation and AI). */
    public List<JsonObject> lowAttendance(Collection<Course> courseList) {
        double min = settings.get().getMinAttendancePercent();
        List<JsonObject> out = new ArrayList<>();
        for (Course c : courseList) {
            for (Student s : courses.studentsOf(c.getId())) {
                Tally t = tally(s.getId(), c.getId());
                if (t.total > 0 && t.percent() < min) {
                    out.add(JsonObject.of("studentId", s.getId(), "studentCode", s.getStudentId(), "name", s.getFullName(),
                            "courseId", c.getId(), "courseCode", c.getCode(), "percent", t.percent()));
                }
            }
        }
        out.sort(Comparator.comparingDouble(o -> o.getDouble("percent", 0)));
        return out;
    }
}
