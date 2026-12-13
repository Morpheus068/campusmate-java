package com.campusmate.service;

import com.campusmate.exception.NotFoundException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.*;
import com.campusmate.model.enums.ExamType;
import com.campusmate.model.enums.NotificationType;
import com.campusmate.repository.Repositories;
import com.campusmate.util.Validator;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

/** Examination scheduling and listing. */
public class ExamService {
    private final Repositories repos;
    private final CourseService courses;
    private final NotificationService notifications;
    private final AuditService audit;

    public ExamService(Repositories repos, CourseService courses, NotificationService notifications, AuditService audit) {
        this.repos = repos;
        this.courses = courses;
        this.notifications = notifications;
        this.audit = audit;
    }

    public List<JsonObject> views(List<Examination> exams) {
        Map<String, Course> cs = new HashMap<>();
        for (Course c : repos.courses.findAll()) cs.put(c.getId(), c);
        LocalDate today = LocalDate.now();
        return exams.stream().sorted(Comparator.comparing(Examination::getDate).thenComparing(e -> e.getStartTime() == null ? LocalTime.MIN : e.getStartTime()))
                .map(e -> {
                    JsonObject o = e.toApiJson();
                    Course c = cs.get(e.getCourseId());
                    o.put("courseCode", c == null ? "?" : c.getCode());
                    o.put("courseTitle", c == null ? "" : c.getTitle());
                    long days = java.time.temporal.ChronoUnit.DAYS.between(today, e.getDate());
                    o.put("daysLeft", days);
                    o.put("upcoming", days >= 0);
                    return o;
                }).collect(Collectors.toList());
    }

    public List<JsonObject> forStudent(Student s, boolean upcomingOnly) {
        Set<String> ids = courses.enrolledCourseIds(s.getId());
        LocalDate today = LocalDate.now();
        return views(repos.examinations.findWhere(e -> e.isPublished() && ids.contains(e.getCourseId())
                && (!upcomingOnly || !e.getDate().isBefore(today))));
    }

    public List<JsonObject> forTeacher(Teacher t) {
        Set<String> ids = courses.coursesOfTeacher(t.getId()).stream().map(Course::getId).collect(Collectors.toSet());
        return views(repos.examinations.findWhere(e -> ids.contains(e.getCourseId())));
    }

    public List<JsonObject> all() { return views(repos.examinations.findAll()); }

    public Examination save(User user, String id, JsonObject body) {
        Validator v = new Validator(body);
        String courseId = v.requiredString("courseId", 1, 40);
        ExamType type = v.requiredEnum("type", ExamType.class);
        String title = v.requiredString("title", 3, 150);
        LocalDate date = v.requiredDate("date");
        LocalTime start = v.requiredTime("startTime");
        LocalTime end = v.requiredTime("endTime");
        String venue = v.requiredString("venue", 1, 80);
        double total = v.requiredDouble("totalMarks", 1, 1000);
        String instructions = v.optionalString("instructions", 3000);
        if (start != null && end != null) v.check(start.isBefore(end), "startTime must be before endTime");
        v.throwIfInvalid();
        Course c = courses.requireManageable(user, courseId);

        Examination e;
        boolean scheduleChanged = false;
        if (id == null) {
            e = new Examination();
            e.setCreatedBy(user.getId());
        } else {
            e = repos.examinations.findById(id).orElseThrow(() -> new NotFoundException("Examination"));
            courses.requireManageable(user, e.getCourseId());
            scheduleChanged = !date.equals(e.getDate()) || !start.equals(e.getStartTime()) || !venue.equals(e.getVenue());
        }
        boolean wasPublished = e.isPublished();
        e.setCourseId(c.getId()); e.setType(type); e.setTitle(title); e.setDate(date); e.setStartTime(start);
        e.setEndTime(end); e.setVenue(venue); e.setTotalMarks(total); e.setInstructions(instructions == null ? "" : instructions);
        e.setPublished(body.getBoolean("published", id == null || e.isPublished()));
        repos.examinations.save(e);
        audit.log(user, id == null ? "EXAM_CREATED" : "EXAM_UPDATED", "Examination", e.getId(), c.getCode() + " " + title);

        List<String> studentIds = courses.studentsOf(c.getId()).stream().map(Student::getId).collect(Collectors.toList());
        if (e.isPublished() && !wasPublished) {
            notifications.notifyMany(studentIds, NotificationType.EXAM_PUBLISHED, "New exam: " + title,
                    c.getCode() + " · " + date + " " + start + " · " + venue, "#/student/examinations");
        } else if (e.isPublished() && scheduleChanged) {
            notifications.notifyMany(studentIds, NotificationType.EXAM_SCHEDULE_CHANGED, "Exam schedule changed: " + title,
                    "New time: " + date + " " + start + " at " + venue, "#/student/examinations");
        }
        return e;
    }

    public void delete(User user, String id) {
        Examination e = repos.examinations.findById(id).orElseThrow(() -> new NotFoundException("Examination"));
        courses.requireManageable(user, e.getCourseId());
        repos.examinations.deleteById(id);
        audit.log(user, "EXAM_DELETED", "Examination", id, e.getTitle());
    }
}
