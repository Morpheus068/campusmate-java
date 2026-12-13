package com.campusmate.service;

import com.campusmate.exception.BusinessRuleException;
import com.campusmate.exception.NotFoundException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.*;
import com.campusmate.model.enums.AssignmentStatus;
import com.campusmate.model.enums.NotificationType;
import com.campusmate.repository.Repositories;
import com.campusmate.util.Validator;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** Assignments (teacher side) and assignment progress / submissions (student side). */
public class AssignmentService {
    private final Repositories repos;
    private final CourseService courses;
    private final NotificationService notifications;
    private final AuditService audit;

    public AssignmentService(Repositories repos, CourseService courses, NotificationService notifications, AuditService audit) {
        this.repos = repos;
        this.courses = courses;
        this.notifications = notifications;
        this.audit = audit;
    }

    private List<JsonObject> views(List<Assignment> list, String studentId) {
        Map<String, Course> cs = new HashMap<>();
        for (Course c : repos.courses.findAll()) cs.put(c.getId(), c);
        Map<String, AssignmentProgress> progress = new HashMap<>();
        if (studentId != null) {
            for (AssignmentProgress p : repos.assignmentProgress.findWhere(p -> studentId.equals(p.getStudentId()))) progress.put(p.getAssignmentId(), p);
        }
        LocalDateTime now = LocalDateTime.now();
        return list.stream().sorted(Comparator.comparing(Assignment::getDeadline)).map(a -> {
            JsonObject o = a.toApiJson();
            Course c = cs.get(a.getCourseId());
            o.put("courseCode", c == null ? "?" : c.getCode());
            o.put("courseTitle", c == null ? "" : c.getTitle());
            o.put("overdue", a.getDeadline().isBefore(now));
            o.put("hoursLeft", java.time.Duration.between(now, a.getDeadline()).toHours());
            if (studentId != null) {
                AssignmentProgress p = progress.get(a.getId());
                o.put("progress", p == null ? AssignmentStatus.NOT_STARTED : p.getStatus());
                o.put("submissionText", p == null ? null : p.getSubmissionText());
                o.put("submittedAt", p == null ? null : p.getSubmittedAt());
                repos.marks.findFirst(m -> m.getStudentId().equals(studentId) && m.getCourseId().equals(a.getCourseId())
                        && m.getTitle().equalsIgnoreCase(a.getTitle()) && m.getStatus() == com.campusmate.model.enums.MarkStatus.PUBLISHED)
                        .ifPresent(m -> o.put("marksObtained", m.getObtained()));
            } else {
                long submitted = repos.assignmentProgress.countWhere(p -> a.getId().equals(p.getAssignmentId()) && p.getStatus() == AssignmentStatus.SUBMITTED);
                o.put("submittedCount", submitted);
                o.put("studentCount", courses.studentsOf(a.getCourseId()).size());
            }
            return o;
        }).collect(Collectors.toList());
    }

    public List<JsonObject> forStudent(Student s) {
        Set<String> ids = courses.enrolledCourseIds(s.getId());
        return views(repos.assignments.findWhere(a -> a.isPublished() && ids.contains(a.getCourseId())), s.getId());
    }

    /** Pending = not submitted / completed and not more than 7 days overdue. */
    public List<JsonObject> pendingForStudent(Student s) {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(7);
        return forStudent(s).stream().filter(o -> {
            String p = o.getString("progress");
            return !p.equals("SUBMITTED") && !p.equals("COMPLETED") && o.getDateTime("deadline").isAfter(cutoff);
        }).collect(Collectors.toList());
    }

    public List<JsonObject> forTeacher(Teacher t) {
        Set<String> ids = courses.coursesOfTeacher(t.getId()).stream().map(Course::getId).collect(Collectors.toSet());
        return views(repos.assignments.findWhere(a -> ids.contains(a.getCourseId())), null);
    }

    public List<JsonObject> all() { return views(repos.assignments.findAll(), null); }

    public AssignmentProgress updateProgress(Student s, String assignmentId, JsonObject body) {
        Assignment a = repos.assignments.findById(assignmentId).orElseThrow(() -> new NotFoundException("Assignment"));
        if (!courses.enrolledCourseIds(s.getId()).contains(a.getCourseId())) throw new NotFoundException("Assignment");
        Validator v = new Validator(body);
        AssignmentStatus status = v.requiredEnum("status", AssignmentStatus.class);
        String text = v.optionalString("submissionText", 5000);
        v.throwIfInvalid();
        AssignmentProgress p = repos.assignmentProgress.findFirst(x -> x.getAssignmentId().equals(assignmentId) && x.getStudentId().equals(s.getId()))
                .orElseGet(AssignmentProgress::new);
        if (p.getStatus() == AssignmentStatus.SUBMITTED && status != AssignmentStatus.SUBMITTED) {
            throw new BusinessRuleException("This assignment is already submitted");
        }
        if (status == AssignmentStatus.SUBMITTED) {
            if (text == null || text.isBlank()) throw new BusinessRuleException("Add your submission (a link or text) before submitting");
            p.setSubmittedAt(LocalDateTime.now().withNano(0));
            p.setSubmissionText(text);
        } else if (text != null) {
            p.setSubmissionText(text);
        }
        p.setAssignmentId(assignmentId);
        p.setStudentId(s.getId());
        p.setStatus(status);
        repos.assignmentProgress.save(p);
        return p;
    }

    public List<JsonObject> submissions(User user, String assignmentId) {
        Assignment a = repos.assignments.findById(assignmentId).orElseThrow(() -> new NotFoundException("Assignment"));
        courses.requireManageable(user, a.getCourseId());
        Map<String, AssignmentProgress> map = new HashMap<>();
        for (AssignmentProgress p : repos.assignmentProgress.findWhere(p -> assignmentId.equals(p.getAssignmentId()))) map.put(p.getStudentId(), p);
        List<JsonObject> out = new ArrayList<>();
        for (Student s : courses.studentsOf(a.getCourseId())) {
            AssignmentProgress p = map.get(s.getId());
            out.add(JsonObject.of("studentId", s.getId(), "studentCode", s.getStudentId(), "name", s.getFullName(),
                    "status", p == null ? AssignmentStatus.NOT_STARTED : p.getStatus(),
                    "submissionText", p == null ? null : p.getSubmissionText(),
                    "submittedAt", p == null ? null : p.getSubmittedAt(),
                    "late", p != null && p.getSubmittedAt() != null && p.getSubmittedAt().isAfter(a.getDeadline())));
        }
        return out;
    }

    public Assignment save(User user, String id, JsonObject body) {
        Validator v = new Validator(body);
        String courseId = v.requiredString("courseId", 1, 40);
        String title = v.requiredString("title", 3, 150);
        String desc = v.optionalString("description", 5000);
        LocalDateTime deadline = v.requiredDateTime("deadline");
        double total = v.requiredDouble("totalMarks", 0, 1000);
        String url = v.optionalString("attachmentUrl", 500);
        if (url != null) v.check(url.startsWith("https://") || url.startsWith("http://"), "attachmentUrl must be an http(s) link");
        v.throwIfInvalid();
        Course c = courses.requireManageable(user, courseId);
        Assignment a;
        LocalDateTime oldDeadline = null;
        if (id == null) {
            a = new Assignment();
            a.setCreatedBy(user.getId());
        } else {
            a = repos.assignments.findById(id).orElseThrow(() -> new NotFoundException("Assignment"));
            courses.requireManageable(user, a.getCourseId());
            oldDeadline = a.getDeadline();
        }
        a.setCourseId(c.getId()); a.setTitle(title); a.setDescription(desc == null ? "" : desc); a.setDeadline(deadline);
        a.setTotalMarks(total); a.setAttachmentUrl(url); a.setPublished(body.getBoolean("published", true));
        repos.assignments.save(a);
        audit.log(user, id == null ? "ASSIGNMENT_CREATED" : "ASSIGNMENT_UPDATED", "Assignment", a.getId(), c.getCode() + " " + title);
        List<String> studentIds = courses.studentsOf(c.getId()).stream().map(Student::getId).collect(Collectors.toList());
        if (id == null && a.isPublished()) {
            notifications.notifyMany(studentIds, NotificationType.ASSIGNMENT_PUBLISHED, "New assignment: " + title,
                    c.getCode() + " · due " + deadline.toString().replace('T', ' '), "#/student/assignments");
        } else if (oldDeadline != null && !oldDeadline.equals(deadline)) {
            notifications.notifyMany(studentIds, NotificationType.ASSIGNMENT_DEADLINE_CHANGED, "Deadline changed: " + title,
                    "New deadline: " + deadline.toString().replace('T', ' '), "#/student/assignments");
        }
        return a;
    }

    public void delete(User user, String id) {
        Assignment a = repos.assignments.findById(id).orElseThrow(() -> new NotFoundException("Assignment"));
        courses.requireManageable(user, a.getCourseId());
        repos.assignments.deleteById(id);
        repos.assignmentProgress.deleteWhere(p -> id.equals(p.getAssignmentId()));
        audit.log(user, "ASSIGNMENT_DELETED", "Assignment", id, a.getTitle());
    }
}
