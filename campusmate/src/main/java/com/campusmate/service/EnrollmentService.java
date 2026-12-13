package com.campusmate.service;

import com.campusmate.exception.BusinessRuleException;
import com.campusmate.exception.NotFoundException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.*;
import com.campusmate.model.enums.EnrollmentPolicy;
import com.campusmate.model.enums.EnrollmentStatus;
import com.campusmate.model.enums.NotificationType;
import com.campusmate.repository.Repositories;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Course enrollment with all academic rules:
 * enrollment window, closed courses, duplicates, capacity, prerequisites,
 * credit limit, routine clashes and approval policy.
 */
public class EnrollmentService {
    private final Repositories repos;
    private final CourseService courses;
    private final SettingsService settings;
    private final NotificationService notifications;
    private final AuditService audit;

    public EnrollmentService(Repositories repos, CourseService courses, SettingsService settings,
                             NotificationService notifications, AuditService audit) {
        this.repos = repos;
        this.courses = courses;
        this.settings = settings;
        this.notifications = notifications;
        this.audit = audit;
    }

    /** Returns every rule the request would break (empty list = allowed). */
    public List<String> check(Student student, Course course, boolean adminOverride) {
        List<String> problems = new ArrayList<>();
        Semester semester = repos.semesters.findById(course.getSemesterId()).orElse(null);
        Semester current = courses.currentSemester();
        if (semester == null || current == null || !semester.getId().equals(current.getId())) {
            problems.add("Only courses of the current semester can be taken");
        }
        if (!adminOverride) {
            if (semester != null && !semester.isEnrollmentOpenOn(LocalDate.now())) {
                problems.add("The enrollment period is closed (" + semester.getEnrollmentStart() + " to " + semester.getEnrollmentEnd() + ")");
            }
            if (course.getPolicy() == EnrollmentPolicy.CLOSED) problems.add("Enrollment for this course is closed");
        }

        List<Enrollment> mine = repos.enrollments.findWhere(e -> student.getId().equals(e.getStudentId()));
        Map<String, Course> courseById = new HashMap<>();
        for (Course c : repos.courses.findAll()) courseById.put(c.getId(), c);

        for (Enrollment e : mine) {
            Course other = courseById.get(e.getCourseId());
            if (other == null) continue;
            boolean sameCourse = other.getCode().equalsIgnoreCase(course.getCode());
            if (sameCourse && e.isActive()) problems.add("You already have an active enrollment in " + course.getCode());
        }
        boolean passedBefore = repos.results.findFirst(r -> student.getId().equals(r.getStudentId()) && r.isPublished()
                && course.getCode().equalsIgnoreCase(r.getCourseCode()) && r.getGradePoint() > 0).isPresent();
        if (passedBefore) problems.add("You have already passed " + course.getCode());

        long seatsTaken = repos.enrollments.countWhere(e -> course.getId().equals(e.getCourseId()) && e.isActive());
        if (seatsTaken >= course.getCapacity()) problems.add("The course is full (" + course.getCapacity() + " seats)");

        Set<String> passedCodes = repos.results.findWhere(r -> student.getId().equals(r.getStudentId()) && r.isPublished() && r.getGradePoint() > 0)
                .stream().map(r -> r.getCourseCode().toUpperCase()).collect(Collectors.toSet());
        for (Enrollment e : mine) {
            if (e.getStatus() == EnrollmentStatus.COMPLETED && courseById.containsKey(e.getCourseId())) {
                passedCodes.add(courseById.get(e.getCourseId()).getCode().toUpperCase());
            }
        }
        List<String> missing = course.getPrerequisites().stream().filter(p -> !passedCodes.contains(p.toUpperCase())).collect(Collectors.toList());
        if (!missing.isEmpty()) problems.add("Missing prerequisite(s): " + String.join(", ", missing));

        double credits = 0;
        for (Enrollment e : mine) {
            Course c = courseById.get(e.getCourseId());
            if (c != null && e.isActive() && Objects.equals(c.getSemesterId(), course.getSemesterId())) {
                credits += c.getCredits();
                boolean sameCode = c.getCode().equalsIgnoreCase(course.getCode());
                if (!sameCode && c.conflictsWith(course)) problems.add("Class time clashes with " + c.getCode() + " (" + c.getTitle() + ")");
            }
        }
        double max = settings.get().getMaxCredits();
        if (credits + course.getCredits() > max) {
            problems.add("Credit limit exceeded: you have " + fmt(credits) + " credits and the maximum is " + fmt(max));
        }
        return problems;
    }

    public Enrollment request(Student student, String courseId) {
        Course course = courses.require(courseId);
        List<String> problems = check(student, course, false);
        if (!problems.isEmpty()) throw new BusinessRuleException(String.join(". ", problems));
        Enrollment e = new Enrollment();
        e.setStudentId(student.getId());
        e.setCourseId(course.getId());
        e.setSemesterId(course.getSemesterId());
        if (course.getPolicy() == EnrollmentPolicy.APPROVAL_REQUIRED) {
            e.setStatus(EnrollmentStatus.PENDING_APPROVAL);
            repos.enrollments.save(e);
            notifications.notifyMany(notifications.adminIds(), NotificationType.ENROLLMENT_REQUEST, "Enrollment request",
                    student.getFullName() + " requested " + course.getCode() + " " + course.getTitle(), "#/admin/enrollments");
        } else {
            e.setStatus(EnrollmentStatus.ENROLLED);
            e.setDecidedAt(LocalDateTime.now().withNano(0));
            e.setDecidedBy("system");
            repos.enrollments.save(e);
        }
        audit.log(student, "ENROLLMENT_REQUESTED", "Enrollment", e.getId(), course.getCode() + " -> " + e.getStatus());
        return e;
    }

    public Enrollment drop(Student student, String enrollmentId) {
        Enrollment e = repos.enrollments.findById(enrollmentId).filter(x -> student.getId().equals(x.getStudentId()))
                .orElseThrow(() -> new NotFoundException("Enrollment"));
        if (!e.isActive()) throw new BusinessRuleException("Only pending or enrolled courses can be dropped");
        Semester s = repos.semesters.findById(e.getSemesterId()).orElse(null);
        if (s != null && !s.isEnrollmentOpenOn(LocalDate.now())) throw new BusinessRuleException("The add/drop period is over");
        e.setStatus(EnrollmentStatus.DROPPED);
        e.setDecidedAt(LocalDateTime.now().withNano(0));
        e.setDecidedBy(student.getId());
        repos.enrollments.save(e);
        audit.log(student, "ENROLLMENT_DROPPED", "Enrollment", e.getId(), "Dropped " + e.getCourseId());
        return e;
    }

    public Enrollment decide(User admin, String enrollmentId, boolean approve, String note) {
        Enrollment e = repos.enrollments.findById(enrollmentId).orElseThrow(() -> new NotFoundException("Enrollment"));
        if (e.getStatus() != EnrollmentStatus.PENDING_APPROVAL) throw new BusinessRuleException("This request was already decided");
        Course c = courses.require(e.getCourseId());
        if (approve) {
            long taken = repos.enrollments.countWhere(x -> c.getId().equals(x.getCourseId()) && x.getStatus() == EnrollmentStatus.ENROLLED);
            if (taken >= c.getCapacity()) throw new BusinessRuleException("Course is full");
        }
        e.setStatus(approve ? EnrollmentStatus.ENROLLED : EnrollmentStatus.REJECTED);
        e.setDecidedAt(LocalDateTime.now().withNano(0));
        e.setDecidedBy(admin.getId());
        e.setNote(note);
        repos.enrollments.save(e);
        notifications.notify(e.getStudentId(), approve ? NotificationType.ENROLLMENT_APPROVED : NotificationType.ENROLLMENT_REJECTED,
                approve ? "Enrollment approved" : "Enrollment rejected",
                c.getCode() + " " + c.getTitle() + (note == null || note.isBlank() ? "" : " — " + note), "#/student/courses");
        audit.log(admin, approve ? "ENROLLMENT_APPROVED" : "ENROLLMENT_REJECTED", "Enrollment", e.getId(), c.getCode());
        return e;
    }

    /** Admin enrolls a student directly (skips window/policy, keeps other rules). */
    public Enrollment adminEnroll(User admin, String studentId, String courseId) {
        Student s = repos.users.findStudent(studentId).orElseThrow(() -> new NotFoundException("Student"));
        Course c = courses.require(courseId);
        List<String> problems = check(s, c, true);
        if (!problems.isEmpty()) throw new BusinessRuleException(String.join(". ", problems));
        Enrollment e = new Enrollment();
        e.setStudentId(s.getId()); e.setCourseId(c.getId()); e.setSemesterId(c.getSemesterId());
        e.setStatus(EnrollmentStatus.ENROLLED); e.setDecidedAt(LocalDateTime.now().withNano(0)); e.setDecidedBy(admin.getId());
        repos.enrollments.save(e);
        audit.log(admin, "ENROLLMENT_CREATED", "Enrollment", e.getId(), s.getStudentId() + " -> " + c.getCode());
        return e;
    }

    public void adminRemove(User admin, String enrollmentId) {
        Enrollment e = repos.enrollments.findById(enrollmentId).orElseThrow(() -> new NotFoundException("Enrollment"));
        repos.enrollments.deleteById(enrollmentId);
        audit.log(admin, "ENROLLMENT_REMOVED", "Enrollment", enrollmentId, e.getStudentId() + " / " + e.getCourseId());
    }

    public List<JsonObject> views(List<Enrollment> list) {
        Map<String, Course> cs = new HashMap<>();
        for (Course c : repos.courses.findAll()) cs.put(c.getId(), c);
        Map<String, User> us = new HashMap<>();
        for (User u : repos.users.findAll()) us.put(u.getId(), u);
        Map<String, Semester> ss = new HashMap<>();
        for (Semester s : repos.semesters.findAll()) ss.put(s.getId(), s);
        return list.stream().sorted(Comparator.comparing(Enrollment::getCreatedAt).reversed()).map(e -> {
            JsonObject o = e.toApiJson();
            Course c = cs.get(e.getCourseId());
            User s = us.get(e.getStudentId());
            o.put("courseCode", c == null ? "?" : c.getCode());
            o.put("courseTitle", c == null ? "Deleted course" : c.getTitle());
            o.put("credits", c == null ? 0 : c.getCredits());
            o.put("studentName", s == null ? "?" : s.getFullName());
            o.put("studentCode", s == null ? "?" : s.getCode());
            Semester sem = ss.get(e.getSemesterId());
            o.put("semesterName", sem == null ? "" : sem.getName());
            return o;
        }).collect(Collectors.toList());
    }

    public List<JsonObject> historyOf(String studentId) {
        return views(repos.enrollments.findWhere(e -> studentId.equals(e.getStudentId())));
    }

    public List<JsonObject> adminList(String status) {
        return views(repos.enrollments.findWhere(e -> status == null || status.isBlank() || e.getStatus().name().equalsIgnoreCase(status)));
    }

    private static String fmt(double d) { return d == Math.floor(d) ? String.valueOf((long) d) : String.valueOf(d); }
}
