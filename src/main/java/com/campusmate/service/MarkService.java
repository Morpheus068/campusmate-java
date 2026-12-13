package com.campusmate.service;

import com.campusmate.exception.BusinessRuleException;
import com.campusmate.exception.NotFoundException;
import com.campusmate.exception.ValidationException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.*;
import com.campusmate.model.enums.MarkComponent;
import com.campusmate.model.enums.MarkStatus;
import com.campusmate.model.enums.NotificationType;
import com.campusmate.repository.Repositories;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Marks entry and approval workflow: DRAFT -> SUBMITTED -> APPROVED -> PUBLISHED.
 * Teachers create/edit drafts and submit them; administrators approve and publish.
 * Students only ever see PUBLISHED marks.
 */
public class MarkService {
    private final Repositories repos;
    private final CourseService courses;
    private final NotificationService notifications;
    private final AuditService audit;

    public MarkService(Repositories repos, CourseService courses, NotificationService notifications, AuditService audit) {
        this.repos = repos;
        this.courses = courses;
        this.notifications = notifications;
        this.audit = audit;
    }

    /** Groups marks into assessments (course + component + title). */
    public List<JsonObject> assessments(List<Mark> marks) {
        Map<String, List<Mark>> groups = new LinkedHashMap<>();
        for (Mark m : marks) groups.computeIfAbsent(m.groupKey(), k -> new ArrayList<>()).add(m);
        Map<String, Course> cs = new HashMap<>();
        for (Course c : repos.courses.findAll()) cs.put(c.getId(), c);
        Map<String, User> us = new HashMap<>();
        for (User u : repos.users.findAll()) us.put(u.getId(), u);
        List<JsonObject> out = new ArrayList<>();
        for (List<Mark> g : groups.values()) {
            Mark first = g.get(0);
            Course c = cs.get(first.getCourseId());
            double avg = g.stream().mapToDouble(Mark::getObtained).average().orElse(0);
            List<JsonObject> entries = g.stream().map(m -> {
                User s = us.get(m.getStudentId());
                return JsonObject.of("markId", m.getId(), "studentId", m.getStudentId(), "studentCode", s == null ? "?" : s.getCode(),
                        "name", s == null ? "?" : s.getFullName(), "obtained", m.getObtained());
            }).sorted(Comparator.comparing(o -> o.getString("studentCode"))).collect(Collectors.toList());
            User teacher = us.get(first.getEnteredBy());
            out.add(JsonObject.of("courseId", first.getCourseId(), "courseCode", c == null ? "?" : c.getCode(),
                    "courseTitle", c == null ? "" : c.getTitle(), "component", first.getComponent(), "title", first.getTitle(),
                    "total", first.getTotal(), "status", first.getStatus(), "count", g.size(),
                    "average", Math.round(avg * 10) / 10.0, "enteredBy", teacher == null ? "" : teacher.getFullName(),
                    "updatedAt", g.stream().map(Mark::getUpdatedAt).max(Comparator.naturalOrder()).orElse(null),
                    "entries", entries));
        }
        out.sort(Comparator.comparing((JsonObject o) -> o.getString("courseCode")).thenComparing(o -> o.getString("title")));
        return out;
    }

    public List<JsonObject> forCourse(User user, String courseId) {
        courses.requireManageable(user, courseId);
        return assessments(repos.marks.findWhere(m -> courseId.equals(m.getCourseId())));
    }

    /** Teacher saves (creates or edits) an assessment as DRAFT. */
    public List<Mark> saveDraft(User user, JsonObject body) {
        String courseId = body.getString("courseId");
        if (courseId == null) throw new ValidationException("courseId is required");
        Course c = courses.requireManageable(user, courseId);
        MarkComponent component = body.getEnum("component", MarkComponent.class, null);
        String title = body.getString("title", "").trim();
        double total = body.getDouble("total", -1);
        List<String> errors = new ArrayList<>();
        if (component == null) errors.add("component is required");
        if (title.length() < 2 || title.length() > 80) errors.add("title must be 2-80 characters");
        if (total <= 0 || total > 1000) errors.add("total must be between 1 and 1000");
        Set<String> enrolled = courses.studentsOf(courseId).stream().map(Student::getId).collect(Collectors.toSet());
        Map<String, Double> values = new LinkedHashMap<>();
        for (JsonObject e : body.getObjectList("entries")) {
            String sid = e.getString("studentId");
            Double obtained = e.getDoubleOrNull("obtained");
            if (sid == null || !enrolled.contains(sid)) { errors.add("Student " + sid + " is not enrolled"); continue; }
            if (obtained == null) continue; // blank = not entered yet
            if (obtained < 0 || obtained > total) errors.add("Marks for " + sid + " must be between 0 and " + total);
            values.put(sid, obtained);
        }
        if (values.isEmpty()) errors.add("Enter marks for at least one student");
        if (!errors.isEmpty()) throw new ValidationException(errors);

        List<Mark> existing = repos.marks.findWhere(m -> courseId.equals(m.getCourseId()) && m.getComponent() == component
                && m.getTitle().equalsIgnoreCase(title));
        for (Mark m : existing) {
            if (m.getStatus() != MarkStatus.DRAFT) throw new BusinessRuleException("These marks are already " + m.getStatus() + " and cannot be edited");
        }
        Map<String, Mark> byStudent = new HashMap<>();
        for (Mark m : existing) byStudent.put(m.getStudentId(), m);
        List<Mark> toSave = new ArrayList<>();
        for (Map.Entry<String, Double> e : values.entrySet()) {
            Mark m = byStudent.getOrDefault(e.getKey(), new Mark());
            m.setCourseId(courseId); m.setStudentId(e.getKey()); m.setComponent(component); m.setTitle(title);
            m.setTotal(total); m.setObtained(e.getValue()); m.setStatus(MarkStatus.DRAFT); m.setEnteredBy(user.getId());
            toSave.add(m);
        }
        repos.marks.saveAll(toSave);
        audit.log(user, "MARKS_SAVED", "Marks", courseId, c.getCode() + " " + component + " " + title + " (" + toSave.size() + ")");
        return toSave;
    }

    private List<Mark> group(String courseId, String component, String title) {
        List<Mark> g = repos.marks.findWhere(m -> m.getCourseId().equals(courseId) && m.getComponent().name().equalsIgnoreCase(component)
                && m.getTitle().equalsIgnoreCase(title));
        if (g.isEmpty()) throw new NotFoundException("Assessment");
        return g;
    }

    private List<Mark> transition(User user, JsonObject body, MarkStatus from, MarkStatus to, String action) {
        String courseId = body.getString("courseId");
        if (courseId == null) throw new ValidationException("courseId is required");
        Course c = courses.requireManageable(user, courseId);
        List<Mark> g = group(courseId, body.getString("component", ""), body.getString("title", ""));
        for (Mark m : g) {
            if (m.getStatus() != from) throw new BusinessRuleException("Assessment must be " + from + " (it is " + m.getStatus() + ")");
        }
        for (Mark m : g) {
            m.setStatus(to);
            if (to == MarkStatus.APPROVED) m.setApprovedBy(user.getId());
            if (to == MarkStatus.PUBLISHED) m.setPublishedAt(LocalDateTime.now().withNano(0));
        }
        repos.marks.saveAll(g);
        audit.log(user, action, "Marks", courseId, c.getCode() + " " + g.get(0).getTitle());
        return g;
    }

    public List<Mark> submit(User teacher, JsonObject body) {
        List<Mark> g = transition(teacher, body, MarkStatus.DRAFT, MarkStatus.SUBMITTED, "MARKS_SUBMITTED");
        Course c = courses.require(g.get(0).getCourseId());
        notifications.notifyMany(notifications.adminIds(), NotificationType.MARKS_SUBMITTED, "Marks submitted for approval",
                c.getCode() + " · " + g.get(0).getTitle() + " by " + teacher.getFullName(), "#/admin/marks");
        return g;
    }

    public List<Mark> approve(User admin, JsonObject body) {
        return transition(admin, body, MarkStatus.SUBMITTED, MarkStatus.APPROVED, "MARKS_APPROVED");
    }

    public List<Mark> returnToDraft(User admin, JsonObject body) {
        List<Mark> g = transition(admin, body, MarkStatus.SUBMITTED, MarkStatus.DRAFT, "MARKS_RETURNED");
        String teacherId = g.get(0).getEnteredBy();
        if (teacherId != null) {
            notifications.notify(teacherId, NotificationType.SYSTEM, "Marks returned for correction",
                    g.get(0).getTitle() + (body.getString("note") == null ? "" : ": " + body.getString("note")), "#/teacher/marks");
        }
        return g;
    }

    public List<Mark> publish(User admin, JsonObject body) {
        List<Mark> g = transition(admin, body, MarkStatus.APPROVED, MarkStatus.PUBLISHED, "MARKS_PUBLISHED");
        Course c = courses.require(g.get(0).getCourseId());
        notifications.notifyMany(g.stream().map(Mark::getStudentId).collect(Collectors.toList()), NotificationType.RESULT_PUBLISHED,
                "Marks published: " + c.getCode(), g.get(0).getTitle() + " marks are now available.", "#/student/results");
        return g;
    }

    public List<JsonObject> adminQueue(String status) {
        return assessments(repos.marks.findWhere(m -> status == null || status.isBlank() || m.getStatus().name().equalsIgnoreCase(status)));
    }

    /** Published marks of a student, grouped per enrolled course. */
    public List<JsonObject> publishedForStudent(Student s) {
        List<JsonObject> out = new ArrayList<>();
        for (Course c : courses.enrolledCourses(s.getId())) {
            List<Mark> ms = repos.marks.findWhere(m -> m.getStudentId().equals(s.getId()) && m.getCourseId().equals(c.getId())
                    && m.getStatus() == MarkStatus.PUBLISHED);
            double obtained = ms.stream().mapToDouble(Mark::getObtained).sum();
            double total = ms.stream().mapToDouble(Mark::getTotal).sum();
            out.add(JsonObject.of("courseId", c.getId(), "code", c.getCode(), "title", c.getTitle(), "credits", c.getCredits(),
                    "obtained", obtained, "total", total, "percent", total == 0 ? null : Math.round(obtained * 1000 / total) / 10.0,
                    "marks", ms.stream().map(m -> JsonObject.of("component", m.getComponent(), "title", m.getTitle(),
                            "obtained", m.getObtained(), "total", m.getTotal(), "publishedAt", m.getPublishedAt())).collect(Collectors.toList())));
        }
        out.sort(Comparator.comparing(o -> o.getString("code")));
        return out;
    }

    /** Teacher's overview of how students are doing in a course. */
    public JsonObject performance(User user, String courseId, AttendanceService attendance) {
        Course c = courses.requireManageable(user, courseId);
        List<JsonObject> rows = new ArrayList<>();
        for (Student s : courses.studentsOf(courseId)) {
            List<Mark> ms = repos.marks.findWhere(m -> m.getStudentId().equals(s.getId()) && m.getCourseId().equals(courseId));
            double obtained = ms.stream().mapToDouble(Mark::getObtained).sum();
            double total = ms.stream().mapToDouble(Mark::getTotal).sum();
            AttendanceService.Tally t = attendance.tally(s.getId(), courseId);
            double pct = total == 0 ? 0 : Math.round(obtained * 1000 / total) / 10.0;
            rows.add(JsonObject.of("studentId", s.getId(), "code", s.getStudentId(), "name", s.getFullName(),
                    "obtained", obtained, "total", total, "percent", total == 0 ? null : pct,
                    "attendance", t.percent(), "atRisk", (total > 0 && pct < 50) || t.percent() < 75));
        }
        return JsonObject.of("course", courses.view(c), "students", rows);
    }
}
