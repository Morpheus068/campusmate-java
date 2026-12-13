package com.campusmate.service;

import com.campusmate.exception.ForbiddenException;
import com.campusmate.exception.NotFoundException;
import com.campusmate.exception.ValidationException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.*;
import com.campusmate.model.enums.AnnouncementScope;
import com.campusmate.model.enums.NotificationType;
import com.campusmate.model.enums.Role;
import com.campusmate.repository.Repositories;
import com.campusmate.util.Validator;
import java.util.*;
import java.util.stream.Collectors;

/** Announcements with academic targeting (university, department, course, ...). */
public class AnnouncementService {
    private final Repositories repos;
    private final CourseService courses;
    private final NotificationService notifications;
    private final AuditService audit;

    public AnnouncementService(Repositories repos, CourseService courses, NotificationService notifications, AuditService audit) {
        this.repos = repos;
        this.courses = courses;
        this.notifications = notifications;
        this.audit = audit;
    }

    /** Does this announcement target this student? */
    private boolean targets(Announcement a, Student s, Set<String> courseIds) {
        String t = a.getTargetId();
        switch (a.getScope()) {
            case UNIVERSITY: return true;
            case DEPARTMENT: return Objects.equals(t, s.getDepartmentId());
            case PROGRAM: return Objects.equals(t, s.getProgramId());
            case SEMESTER: return Objects.equals(t, s.getSemesterId());
            case BATCH: return Objects.equals(t, s.getBatch());
            case SECTION: return Objects.equals(t, s.getBatch() + ":" + s.getSection());
            case COURSE: return courseIds.contains(t);
            default: return false;
        }
    }

    public List<JsonObject> visibleTo(User user, int limit) {
        List<Announcement> all = repos.announcements.findAll();
        List<Announcement> visible;
        if (user instanceof Student) {
            Student s = (Student) user;
            Set<String> courseIds = courses.enrolledCourseIds(s.getId());
            visible = all.stream().filter(a -> targets(a, s, courseIds)).collect(Collectors.toList());
        } else if (user instanceof Teacher) {
            Teacher t = (Teacher) user;
            Set<String> own = courses.coursesOfTeacher(t.getId()).stream().map(Course::getId).collect(Collectors.toSet());
            visible = all.stream().filter(a -> a.getScope() == AnnouncementScope.UNIVERSITY
                    || (a.getScope() == AnnouncementScope.DEPARTMENT && Objects.equals(a.getTargetId(), t.getDepartmentId()))
                    || (a.getScope() == AnnouncementScope.COURSE && own.contains(a.getTargetId()))
                    || t.getId().equals(a.getAuthorId())).collect(Collectors.toList());
        } else {
            visible = all;
        }
        return views(visible).stream().limit(limit).collect(Collectors.toList());
    }

    private List<JsonObject> views(List<Announcement> list) {
        Map<String, Course> cs = new HashMap<>();
        for (Course c : repos.courses.findAll()) cs.put(c.getId(), c);
        Map<String, Department> ds = new HashMap<>();
        for (Department d : repos.departments.findAll()) ds.put(d.getId(), d);
        return list.stream()
                .sorted(Comparator.comparing(Announcement::isPinned).reversed().thenComparing(Comparator.comparing(Announcement::getCreatedAt).reversed()))
                .map(a -> {
                    JsonObject o = a.toApiJson();
                    String label;
                    switch (a.getScope()) {
                        case COURSE: Course c = cs.get(a.getTargetId()); label = c == null ? "Course" : c.getCode(); break;
                        case DEPARTMENT: Department d = ds.get(a.getTargetId()); label = d == null ? "Department" : d.getCode(); break;
                        case UNIVERSITY: label = "University"; break;
                        default: label = a.getScope().name().charAt(0) + a.getScope().name().substring(1).toLowerCase() + " " + a.getTargetId();
                    }
                    o.put("targetLabel", label);
                    return o;
                }).collect(Collectors.toList());
    }

    public Announcement create(User user, JsonObject body) {
        Validator v = new Validator(body);
        String title = v.requiredString("title", 3, 150);
        String text = v.requiredString("body", 3, 5000);
        AnnouncementScope scope = v.optionalEnum("scope", AnnouncementScope.class, AnnouncementScope.UNIVERSITY);
        String targetId = v.optionalString("targetId", 60);
        v.check(scope == AnnouncementScope.UNIVERSITY || targetId != null, "targetId is required for scope " + scope);
        v.throwIfInvalid();
        if (user.getRole() == Role.TEACHER) {
            if (scope != AnnouncementScope.COURSE) throw new ForbiddenException("Teachers can only post announcements to their own courses");
            courses.requireManageable(user, targetId);
        } else if (user.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Not allowed");
        }
        Announcement a = new Announcement();
        a.setTitle(title); a.setBody(text); a.setScope(scope); a.setTargetId(scope == AnnouncementScope.UNIVERSITY ? null : targetId);
        a.setAuthorId(user.getId()); a.setAuthorName(user.getFullName());
        a.setPinned(user.getRole() == Role.ADMIN && body.getBoolean("pinned", false));
        a.setImportant(body.getBoolean("important", false));
        repos.announcements.save(a);
        audit.log(user, "ANNOUNCEMENT_CREATED", "Announcement", a.getId(), title);

        List<String> recipients;
        if (scope == AnnouncementScope.COURSE) {
            recipients = courses.studentsOf(targetId).stream().map(Student::getId).collect(Collectors.toList());
        } else {
            recipients = repos.users.findStudents().stream().filter(s -> targets(a, s, Set.of()))
                    .map(Student::getId).collect(Collectors.toList());
        }
        notifications.notifyMany(recipients, NotificationType.ANNOUNCEMENT, (a.isImportant() ? "Important: " : "") + title,
                text.length() > 140 ? text.substring(0, 140) + "…" : text, "#/announcements");
        return a;
    }

    public void delete(User user, String id) {
        Announcement a = repos.announcements.findById(id).orElseThrow(() -> new NotFoundException("Announcement"));
        if (user.getRole() != Role.ADMIN && !user.getId().equals(a.getAuthorId())) throw new ForbiddenException("You can only delete your own announcements");
        repos.announcements.deleteById(id);
        audit.log(user, "ANNOUNCEMENT_DELETED", "Announcement", id, a.getTitle());
    }

    public List<JsonObject> byAuthor(User user) {
        return views(repos.announcements.findWhere(a -> user.getId().equals(a.getAuthorId())));
    }

    public List<JsonObject> all() { return views(repos.announcements.findAll()); }
}
