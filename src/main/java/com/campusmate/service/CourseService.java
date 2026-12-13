package com.campusmate.service;

import com.campusmate.exception.BusinessRuleException;
import com.campusmate.exception.ForbiddenException;
import com.campusmate.exception.NotFoundException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.*;
import com.campusmate.model.enums.EnrollmentPolicy;
import com.campusmate.model.enums.EnrollmentStatus;
import com.campusmate.model.enums.NotificationType;
import com.campusmate.model.enums.Role;
import com.campusmate.repository.Repositories;
import com.campusmate.util.Validator;
import java.time.DayOfWeek;
import java.util.*;
import java.util.stream.Collectors;

/** Courses, the class routine and "who teaches / takes what". */
public class CourseService {
    private final Repositories repos;
    private final AuditService audit;
    private final NotificationService notifications;

    public CourseService(Repositories repos, AuditService audit, NotificationService notifications) {
        this.repos = repos;
        this.audit = audit;
        this.notifications = notifications;
    }

    // --------------------------------------------------------------- lookups

    public Semester currentSemester() {
        return repos.semesters.findFirst(Semester::isCurrent)
                .orElseGet(() -> repos.semesters.findAll().stream()
                        .max(Comparator.comparing(s -> s.getStartDate() == null ? java.time.LocalDate.MIN : s.getStartDate()))
                        .orElse(null));
    }

    public Course require(String courseId) {
        return repos.courses.findById(courseId).orElseThrow(() -> new NotFoundException("Course"));
    }

    /** Teachers may only touch their own courses; admins may touch any. */
    public Course requireManageable(User user, String courseId) {
        Course c = require(courseId);
        if (user.getRole() == Role.ADMIN) return c;
        if (user.getRole() == Role.TEACHER && user.getId().equals(c.getTeacherId())) return c;
        throw new ForbiddenException("You are not assigned to this course");
    }

    public List<Course> coursesOfTeacher(String teacherId) {
        Semester cur = currentSemester();
        return repos.courses.findWhere(c -> teacherId.equals(c.getTeacherId())
                && (cur == null || cur.getId().equals(c.getSemesterId())));
    }

    /** Current-semester courses where the student is ENROLLED. */
    public List<Course> enrolledCourses(String studentId) {
        Semester cur = currentSemester();
        Set<String> ids = repos.enrollments.findWhere(e -> studentId.equals(e.getStudentId())
                && e.getStatus() == EnrollmentStatus.ENROLLED
                && (cur == null || cur.getId().equals(e.getSemesterId())))
                .stream().map(Enrollment::getCourseId).collect(Collectors.toSet());
        return repos.courses.findWhere(c -> ids.contains(c.getId()));
    }

    public Set<String> enrolledCourseIds(String studentId) {
        return enrolledCourses(studentId).stream().map(Course::getId).collect(Collectors.toSet());
    }

    public List<Student> studentsOf(String courseId) {
        Set<String> ids = repos.enrollments.findWhere(e -> courseId.equals(e.getCourseId())
                && e.getStatus() == EnrollmentStatus.ENROLLED).stream().map(Enrollment::getStudentId).collect(Collectors.toSet());
        return repos.users.findStudents().stream().filter(s -> ids.contains(s.getId()))
                .sorted(Comparator.comparing(Student::getStudentId, Comparator.nullsLast(String::compareTo)))
                .collect(Collectors.toList());
    }

    // ----------------------------------------------------------------- views

    /** Builds API-friendly course objects with teacher name, seats left, routine text, etc. */
    public List<JsonObject> views(List<Course> courses) {
        Map<String, User> users = new HashMap<>();
        for (User u : repos.users.findAll()) users.put(u.getId(), u);
        Map<String, Semester> sems = new HashMap<>();
        for (Semester s : repos.semesters.findAll()) sems.put(s.getId(), s);
        Map<String, Department> depts = new HashMap<>();
        for (Department d : repos.departments.findAll()) depts.put(d.getId(), d);
        Map<String, Long> active = new HashMap<>();
        for (Enrollment e : repos.enrollments.findAll()) if (e.isActive()) active.merge(e.getCourseId(), 1L, Long::sum);

        List<JsonObject> out = new ArrayList<>();
        for (Course c : courses) {
            JsonObject o = c.toApiJson();
            User t = users.get(c.getTeacherId());
            o.put("teacherName", t == null ? "TBA" : t.getFullName());
            o.put("teacherTitle", t instanceof Teacher ? ((Teacher) t).getDesignation() : "");
            o.put("teacherEmail", t == null ? null : t.getEmail());
            Semester s = sems.get(c.getSemesterId());
            o.put("semesterName", s == null ? "" : s.getName());
            Department d = depts.get(c.getDepartmentId());
            o.put("departmentCode", d == null ? "" : d.getCode());
            long enrolled = active.getOrDefault(c.getId(), 0L);
            o.put("enrolledCount", enrolled);
            o.put("seatsLeft", Math.max(0, c.getCapacity() - enrolled));
            o.put("scheduleText", c.getSlots().stream().map(sl -> shortDay(sl.getDay()) + " " + sl.getStart() + "-" + sl.getEnd())
                    .collect(Collectors.joining(", ")));
            o.put("rooms", c.getSlots().stream().map(ClassSlot::getRoom).distinct().collect(Collectors.joining(", ")));
            out.add(o);
        }
        out.sort(Comparator.comparing(o -> o.getString("code", "")));
        return out;
    }

    public JsonObject view(Course c) { return views(List.of(c)).get(0); }

    public static String shortDay(DayOfWeek d) {
        String n = d.name();
        return n.charAt(0) + n.substring(1, 3).toLowerCase();
    }

    /** Course catalogue of the current semester with optional search and filters. */
    public List<JsonObject> catalogue(String query, String departmentId, String policy) {
        Semester cur = currentSemester();
        String q = query == null ? "" : query.toLowerCase().trim();
        List<Course> list = repos.courses.findWhere(c -> (cur == null || cur.getId().equals(c.getSemesterId()))
                && (q.isEmpty() || (c.getCode() + " " + c.getTitle() + " " + c.getSection() + " " + c.getDescription()).toLowerCase().contains(q))
                && (departmentId == null || departmentId.isBlank() || departmentId.equals(c.getDepartmentId()))
                && (policy == null || policy.isBlank() || c.getPolicy().name().equalsIgnoreCase(policy)));
        if (list.size() > 40) list = new ArrayList<>(list.subList(0, 40));
        return views(list);
    }

    /** Weekly class routine for a set of courses, ordered by day and time. */
    public List<JsonObject> routine(List<Course> courses) {
        Map<String, User> users = new HashMap<>();
        for (User u : repos.users.findAll()) users.put(u.getId(), u);
        List<JsonObject> rows = new ArrayList<>();
        for (Course c : courses) {
            for (ClassSlot s : c.getSlots()) {
                User t = users.get(c.getTeacherId());
                rows.add(JsonObject.of("courseId", c.getId(), "code", c.getCode(), "title", c.getTitle(),
                        "day", s.getDay(), "dayIndex", dayIndex(s.getDay()), "start", s.getStart(), "end", s.getEnd(),
                        "room", s.getRoom(), "teacherName", t == null ? "TBA" : t.getFullName(), "section", c.getSection()));
            }
        }
        rows.sort(Comparator.comparingInt((JsonObject o) -> o.getInt("dayIndex", 0)).thenComparing(o -> o.getString("start")));
        return rows;
    }

    /** Bangladeshi week starts on Saturday. */
    public static int dayIndex(DayOfWeek d) { return (d.getValue() + 1) % 7; }

    // ------------------------------------------------------------ admin CRUD

    public Course create(User admin, JsonObject body) {
        Course c = new Course();
        apply(c, body);
        ensureUniqueCode(c);
        repos.courses.save(c);
        audit.log(admin, "COURSE_CREATED", "Course", c.getId(), c.getCode() + " " + c.getTitle());
        return c;
    }

    public Course update(User admin, String id, JsonObject body) {
        Course c = require(id);
        String oldRoutine = c.getSlots().toString();
        apply(c, body);
        ensureUniqueCode(c);
        repos.courses.save(c);
        audit.log(admin, "COURSE_UPDATED", "Course", c.getId(), c.getCode());
        if (!oldRoutine.equals(c.getSlots().toString())) {
            notifications.notifyMany(studentsOf(c.getId()).stream().map(Student::getId).collect(Collectors.toList()),
                    NotificationType.ROUTINE_UPDATED, "Class routine updated",
                    c.getCode() + " has a new schedule: " + c.getSlots().stream().map(ClassSlot::toString).collect(Collectors.joining("; ")),
                    "#/student/routine");
        }
        return c;
    }

    public void delete(User admin, String id) {
        Course c = require(id);
        long active = repos.enrollments.countWhere(e -> id.equals(e.getCourseId()) && e.isActive());
        if (active > 0) throw new BusinessRuleException("This course has " + active + " active enrollments. Remove them first.");
        repos.courses.deleteById(id);
        audit.log(admin, "COURSE_DELETED", "Course", id, c.getCode());
    }

    private void ensureUniqueCode(Course c) {
        boolean dup = repos.courses.findFirst(o -> !o.getId().equals(c.getId()) && o.getCode().equalsIgnoreCase(c.getCode())
                && Objects.equals(o.getSemesterId(), c.getSemesterId()) && Objects.equals(o.getSection(), c.getSection())).isPresent();
        if (dup) throw new BusinessRuleException("A course with code " + c.getCode() + " and section " + c.getSection() + " already exists in this semester");
    }

    private void apply(Course c, JsonObject body) {
        Validator v = new Validator(body);
        String code = v.requiredString("code", 3, 20);
        String title = v.requiredString("title", 3, 120);
        String description = v.optionalString("description", 2000);
        double credits = v.requiredDouble("credits", 0.5, 6);
        int capacity = v.requiredInt("capacity", 1, 500);
        String semesterId = v.requiredString("semesterId", 1, 40);
        String departmentId = v.requiredString("departmentId", 1, 40);
        String teacherId = v.optionalString("teacherId", 40);
        String section = v.optionalString("section", 10);
        EnrollmentPolicy policy = v.optionalEnum("policy", EnrollmentPolicy.class, EnrollmentPolicy.OPEN);
        List<ClassSlot> slots = new ArrayList<>();
        for (JsonObject s : body.getObjectList("slots")) {
            try {
                ClassSlot slot = ClassSlot.fromJson(s);
                v.check(slot.getStart() != null && slot.getEnd() != null && slot.getStart().isBefore(slot.getEnd()),
                        "Each class slot needs a start time before its end time");
                slots.add(slot);
            } catch (RuntimeException e) {
                v.check(false, "Invalid class slot: use day (SUNDAY..SATURDAY), start and end (HH:mm)");
            }
        }
        if (semesterId != null) v.check(repos.semesters.findById(semesterId).isPresent(), "semesterId does not exist");
        if (departmentId != null) v.check(repos.departments.findById(departmentId).isPresent(), "departmentId does not exist");
        if (teacherId != null) v.check(repos.users.findTeacher(teacherId).isPresent(), "teacherId is not a teacher");
        v.throwIfInvalid();
        c.setCode(code.toUpperCase());
        c.setTitle(title);
        c.setDescription(description == null ? "" : description);
        c.setCredits(credits);
        c.setCapacity(capacity);
        c.setSemesterId(semesterId);
        c.setDepartmentId(departmentId);
        c.setTeacherId(teacherId);
        c.setSection(section == null ? "A" : section);
        c.setPolicy(policy);
        c.setPrerequisites(body.getStringList("prerequisites").stream().map(String::trim).filter(s -> !s.isEmpty())
                .map(String::toUpperCase).collect(Collectors.toList()));
        c.setSlots(slots);
    }
}
