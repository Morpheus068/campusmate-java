package com.campusmate.service;

import com.campusmate.exception.BusinessRuleException;
import com.campusmate.exception.NotFoundException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.*;
import com.campusmate.model.enums.Role;
import com.campusmate.repository.Repositories;
import com.campusmate.util.Validator;
import com.campusmate.web.SessionManager;
import java.util.*;
import java.util.stream.Collectors;

/** Admin management of student and teacher accounts. */
public class UserAdminService {
    private final Repositories repos;
    private final AuthService auth;
    private final AuditService audit;
    private final SessionManager sessions;

    public UserAdminService(Repositories repos, AuthService auth, AuditService audit, SessionManager sessions) {
        this.repos = repos;
        this.auth = auth;
        this.audit = audit;
        this.sessions = sessions;
    }

    public List<JsonObject> students(String query) {
        String q = query == null ? "" : query.toLowerCase();
        Map<String, String> depts = new HashMap<>();
        for (Department d : repos.departments.findAll()) depts.put(d.getId(), d.getCode());
        return repos.users.findStudents().stream()
                .filter(s -> q.isEmpty() || (s.getFullName() + " " + s.getStudentId() + " " + s.getEmail() + " " + s.getUsername()).toLowerCase().contains(q))
                .sorted(Comparator.comparing(Student::getStudentId, Comparator.nullsLast(String::compareTo)))
                .map(s -> s.toApiJson().put("departmentCode", depts.getOrDefault(s.getDepartmentId(), "")))
                .collect(Collectors.toList());
    }

    public List<JsonObject> teachers(String query) {
        String q = query == null ? "" : query.toLowerCase();
        Map<String, String> depts = new HashMap<>();
        for (Department d : repos.departments.findAll()) depts.put(d.getId(), d.getCode());
        return repos.users.findTeachers().stream()
                .filter(t -> q.isEmpty() || (t.getFullName() + " " + t.getEmployeeId() + " " + t.getEmail()).toLowerCase().contains(q))
                .sorted(Comparator.comparing(Teacher::getFullName))
                .map(t -> t.toApiJson().put("departmentCode", depts.getOrDefault(t.getDepartmentId(), ""))
                        .put("courseCount", repos.courses.countWhere(c -> t.getId().equals(c.getTeacherId()))))
                .collect(Collectors.toList());
    }

    public Student saveStudent(User admin, String id, JsonObject body) {
        Student s = id == null ? new Student() : repos.users.findStudent(id).orElseThrow(() -> new NotFoundException("Student"));
        Validator v = new Validator(body);
        String code = v.requiredString("studentId", 3, 30);
        String deptId = v.requiredString("departmentId", 1, 40);
        String progId = v.optionalString("programId", 40);
        String batch = v.optionalString("batch", 20);
        String section = v.optionalString("section", 10);
        String semId = v.optionalString("semesterId", 40);
        int semNo = body.has("semesterNumber") ? v.requiredInt("semesterNumber", 1, 16) : s.getSemesterNumber();
        if (deptId != null) v.check(repos.departments.findById(deptId).isPresent(), "departmentId does not exist");
        if (progId != null) v.check(repos.programs.findById(progId).isPresent(), "programId does not exist");
        commonFields(s, v, body, id == null);
        v.throwIfInvalid();
        if (repos.users.findStudents().stream().anyMatch(o -> !o.getId().equals(s.getId()) && code.equalsIgnoreCase(o.getStudentId()))) {
            throw new BusinessRuleException("Student ID " + code + " already exists");
        }
        s.setStudentId(code); s.setDepartmentId(deptId); s.setProgramId(progId); s.setBatch(batch); s.setSection(section);
        s.setSemesterId(semId); s.setSemesterNumber(semNo);
        repos.users.save(s);
        audit.log(admin, id == null ? "STUDENT_CREATED" : "STUDENT_UPDATED", "Student", s.getId(), code + " " + s.getFullName());
        return s;
    }

    public Teacher saveTeacher(User admin, String id, JsonObject body) {
        Teacher t = id == null ? new Teacher() : repos.users.findTeacher(id).orElseThrow(() -> new NotFoundException("Teacher"));
        Validator v = new Validator(body);
        String code = v.requiredString("employeeId", 2, 30);
        String deptId = v.requiredString("departmentId", 1, 40);
        String designation = v.optionalString("designation", 60);
        String office = v.optionalString("office", 60);
        if (deptId != null) v.check(repos.departments.findById(deptId).isPresent(), "departmentId does not exist");
        commonFields(t, v, body, id == null);
        v.throwIfInvalid();
        if (repos.users.findTeachers().stream().anyMatch(o -> !o.getId().equals(t.getId()) && code.equalsIgnoreCase(o.getEmployeeId()))) {
            throw new BusinessRuleException("Employee ID " + code + " already exists");
        }
        t.setEmployeeId(code); t.setDepartmentId(deptId); t.setDesignation(designation); t.setOffice(office);
        repos.users.save(t);
        audit.log(admin, id == null ? "TEACHER_CREATED" : "TEACHER_UPDATED", "Teacher", t.getId(), code + " " + t.getFullName());
        return t;
    }

    /** Fields every user has (shared by students and teachers - code reuse through the User parent class). */
    private void commonFields(User u, Validator v, JsonObject body, boolean isNew) {
        String username = v.requiredString("username", 3, 40);
        String fullName = v.requiredString("fullName", 3, 100);
        String email = v.email("email", true);
        String phone = v.optionalString("phone", 30);
        String password = body.getString("password");
        if (isNew) v.check(password != null && password.length() >= 6, "password must be at least 6 characters");
        else if (password != null && !password.isEmpty()) v.check(password.length() >= 6, "password must be at least 6 characters");
        if (username != null) {
            v.check(username.matches("^[A-Za-z0-9._-]+$"), "username may only contain letters, digits, dot, dash and underscore");
            v.check(repos.users.findByUsername(username).filter(o -> !o.getId().equals(u.getId())).isEmpty(), "username is already taken");
        }
        if (v.hasErrors()) return;
        u.setUsername(username); u.setFullName(fullName); u.setEmail(email); u.setPhone(phone);
        u.setActive(body.getBoolean("active", u.isActive()));
        if (password != null && !password.isEmpty()) u.setPasswordHash(auth.hash(password));
    }

    public void delete(User admin, String id) {
        User u = repos.users.findById(id).orElseThrow(() -> new NotFoundException("User"));
        if (u.getRole() == Role.ADMIN) throw new BusinessRuleException("Administrator accounts cannot be deleted here");
        if (u instanceof Teacher && repos.courses.findFirst(c -> id.equals(c.getTeacherId())).isPresent()) {
            throw new BusinessRuleException("This teacher is assigned to courses. Reassign them first.");
        }
        repos.users.deleteById(id);
        repos.enrollments.deleteWhere(e -> id.equals(e.getStudentId()));
        repos.assignmentProgress.deleteWhere(p -> id.equals(p.getStudentId()));
        repos.reminders.deleteWhere(r -> id.equals(r.getUserId()));
        repos.notifications.deleteWhere(n -> id.equals(n.getUserId()));
        repos.aiConversations.deleteWhere(c -> id.equals(c.getUserId()));
        sessions.destroyAllFor(id);
        audit.log(admin, "USER_DELETED", u.getRole().getLabel(), id, u.getCode() + " " + u.getFullName());
    }

    public void resetPassword(User admin, String id, String newPassword) {
        User u = repos.users.findById(id).orElseThrow(() -> new NotFoundException("User"));
        AuthService.validateNewPassword(newPassword);
        u.setPasswordHash(auth.hash(newPassword));
        repos.users.save(u);
        sessions.destroyAllFor(id);
        audit.log(admin, "PASSWORD_RESET", "User", id, u.getUsername());
    }
}
