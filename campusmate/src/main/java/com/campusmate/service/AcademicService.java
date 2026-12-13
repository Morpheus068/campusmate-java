package com.campusmate.service;

import com.campusmate.exception.BusinessRuleException;
import com.campusmate.exception.NotFoundException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.*;
import com.campusmate.repository.Repositories;
import com.campusmate.util.Validator;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

/** Academic structure: departments, programs and semesters. */
public class AcademicService {
    private final Repositories repos;
    private final AuditService audit;

    public AcademicService(Repositories repos, AuditService audit) {
        this.repos = repos;
        this.audit = audit;
    }

    // ------------------------------------------------------------ departments

    public List<JsonObject> departments() {
        return repos.departments.findAll().stream().map(d -> {
            JsonObject o = d.toApiJson();
            o.put("courseCount", repos.courses.countWhere(c -> d.getId().equals(c.getDepartmentId())));
            o.put("studentCount", repos.users.findStudents().stream().filter(s -> d.getId().equals(s.getDepartmentId())).count());
            return o;
        }).collect(Collectors.toList());
    }

    public Department saveDepartment(User admin, String id, JsonObject body) {
        Validator v = new Validator(body);
        String code = v.requiredString("code", 2, 12);
        String name = v.requiredString("name", 3, 120);
        String faculty = v.optionalString("faculty", 120);
        v.throwIfInvalid();
        Department d = id == null ? new Department() : repos.departments.findById(id).orElseThrow(() -> new NotFoundException("Department"));
        if (repos.departments.findFirst(o -> !o.getId().equals(d.getId()) && o.getCode().equalsIgnoreCase(code)).isPresent()) {
            throw new BusinessRuleException("Department code " + code + " already exists");
        }
        d.setCode(code.toUpperCase()); d.setName(name); d.setFaculty(faculty);
        repos.departments.save(d);
        audit.log(admin, id == null ? "DEPARTMENT_CREATED" : "DEPARTMENT_UPDATED", "Department", d.getId(), d.getCode());
        return d;
    }

    public void deleteDepartment(User admin, String id) {
        Department d = repos.departments.findById(id).orElseThrow(() -> new NotFoundException("Department"));
        boolean used = repos.courses.findFirst(c -> id.equals(c.getDepartmentId())).isPresent()
                || repos.programs.findFirst(p -> id.equals(p.getDepartmentId())).isPresent()
                || repos.users.findStudents().stream().anyMatch(s -> id.equals(s.getDepartmentId()));
        if (used) throw new BusinessRuleException("Department is in use by programs, courses or students");
        repos.departments.deleteById(id);
        audit.log(admin, "DEPARTMENT_DELETED", "Department", id, d.getCode());
    }

    // --------------------------------------------------------------- programs

    public List<JsonObject> programs() {
        return repos.programs.findAll().stream().map(p -> {
            JsonObject o = p.toApiJson();
            o.put("departmentCode", repos.departments.findById(p.getDepartmentId()).map(Department::getCode).orElse(""));
            return o;
        }).collect(Collectors.toList());
    }

    public Program saveProgram(User admin, String id, JsonObject body) {
        Validator v = new Validator(body);
        String code = v.requiredString("code", 2, 20);
        String name = v.requiredString("name", 3, 150);
        String deptId = v.requiredString("departmentId", 1, 40);
        int credits = v.requiredInt("totalCredits", 1, 400);
        if (deptId != null) v.check(repos.departments.findById(deptId).isPresent(), "departmentId does not exist");
        v.throwIfInvalid();
        Program p = id == null ? new Program() : repos.programs.findById(id).orElseThrow(() -> new NotFoundException("Program"));
        p.setCode(code.toUpperCase()); p.setName(name); p.setDepartmentId(deptId); p.setTotalCredits(credits);
        repos.programs.save(p);
        audit.log(admin, id == null ? "PROGRAM_CREATED" : "PROGRAM_UPDATED", "Program", p.getId(), p.getCode());
        return p;
    }

    public void deleteProgram(User admin, String id) {
        Program p = repos.programs.findById(id).orElseThrow(() -> new NotFoundException("Program"));
        if (repos.users.findStudents().stream().anyMatch(s -> id.equals(s.getProgramId()))) {
            throw new BusinessRuleException("Program has students");
        }
        repos.programs.deleteById(id);
        audit.log(admin, "PROGRAM_DELETED", "Program", id, p.getCode());
    }

    // -------------------------------------------------------------- semesters

    public List<JsonObject> semesters() {
        return repos.semesters.findAll().stream()
                .sorted((a, b) -> String.valueOf(b.getStartDate()).compareTo(String.valueOf(a.getStartDate())))
                .map(s -> {
                    JsonObject o = s.toApiJson();
                    o.put("enrollmentOpenNow", s.isEnrollmentOpenOn(LocalDate.now()));
                    o.put("courseCount", repos.courses.countWhere(c -> s.getId().equals(c.getSemesterId())));
                    return o;
                }).collect(Collectors.toList());
    }

    public Semester saveSemester(User admin, String id, JsonObject body) {
        Validator v = new Validator(body);
        String name = v.requiredString("name", 3, 60);
        LocalDate start = v.requiredDate("startDate");
        LocalDate end = v.requiredDate("endDate");
        LocalDate es = v.optionalDate("enrollmentStart");
        LocalDate ee = v.optionalDate("enrollmentEnd");
        if (start != null && end != null) v.check(start.isBefore(end), "startDate must be before endDate");
        if (es != null && ee != null) v.check(!es.isAfter(ee), "enrollmentStart must be before enrollmentEnd");
        v.throwIfInvalid();
        Semester s = id == null ? new Semester() : repos.semesters.findById(id).orElseThrow(() -> new NotFoundException("Semester"));
        s.setName(name); s.setStartDate(start); s.setEndDate(end); s.setEnrollmentStart(es); s.setEnrollmentEnd(ee);
        boolean makeCurrent = body.getBoolean("current", s.isCurrent());
        s.setCurrent(makeCurrent);
        repos.semesters.save(s);
        if (makeCurrent) { // only one current semester
            List<Semester> others = repos.semesters.findWhere(o -> o.isCurrent() && !o.getId().equals(s.getId()));
            others.forEach(o -> o.setCurrent(false));
            repos.semesters.saveAll(others);
        }
        audit.log(admin, id == null ? "SEMESTER_CREATED" : "SEMESTER_UPDATED", "Semester", s.getId(), s.getName());
        return s;
    }

    public void deleteSemester(User admin, String id) {
        Semester s = repos.semesters.findById(id).orElseThrow(() -> new NotFoundException("Semester"));
        if (repos.courses.findFirst(c -> id.equals(c.getSemesterId())).isPresent()) {
            throw new BusinessRuleException("Semester has courses");
        }
        repos.semesters.deleteById(id);
        audit.log(admin, "SEMESTER_DELETED", "Semester", id, s.getName());
    }
}
