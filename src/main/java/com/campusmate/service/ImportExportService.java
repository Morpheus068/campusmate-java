package com.campusmate.service;

import com.campusmate.exception.ValidationException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.*;
import com.campusmate.repository.Repositories;
import com.campusmate.storage.JsonFileStorage;
import com.campusmate.util.Csv;
import java.util.*;

/** CSV export of main tables, validated CSV import of students, and manual backups. */
public class ImportExportService {
    private final Repositories repos;
    private final UserAdminService users;
    private final JsonFileStorage storage;
    private final AuditService audit;

    public ImportExportService(Repositories repos, UserAdminService users, JsonFileStorage storage, AuditService audit) {
        this.repos = repos;
        this.users = users;
        this.storage = storage;
        this.audit = audit;
    }

    public String export(User admin, String entity) {
        List<List<String>> rows = new ArrayList<>();
        switch (entity) {
            case "students":
                rows.add(List.of("studentId", "fullName", "username", "email", "phone", "departmentCode", "batch", "section", "semesterNumber", "active"));
                for (Student s : repos.users.findStudents()) {
                    rows.add(List.of(s(s.getStudentId()), s(s.getFullName()), s(s.getUsername()), s(s.getEmail()), s(s.getPhone()),
                            deptCode(s.getDepartmentId()), s(s.getBatch()), s(s.getSection()), String.valueOf(s.getSemesterNumber()), String.valueOf(s.isActive())));
                }
                break;
            case "teachers":
                rows.add(List.of("employeeId", "fullName", "username", "email", "departmentCode", "designation", "office"));
                for (Teacher t : repos.users.findTeachers()) {
                    rows.add(List.of(s(t.getEmployeeId()), s(t.getFullName()), s(t.getUsername()), s(t.getEmail()),
                            deptCode(t.getDepartmentId()), s(t.getDesignation()), s(t.getOffice())));
                }
                break;
            case "courses":
                rows.add(List.of("code", "title", "credits", "section", "capacity", "policy", "teacher", "semester", "schedule"));
                for (Course c : repos.courses.findAll()) {
                    rows.add(List.of(c.getCode(), c.getTitle(), String.valueOf(c.getCredits()), s(c.getSection()), String.valueOf(c.getCapacity()),
                            c.getPolicy().name(), repos.users.nameOf(c.getTeacherId()),
                            repos.semesters.findById(c.getSemesterId()).map(Semester::getName).orElse(""), c.getSlots().toString()));
                }
                break;
            case "results":
                rows.add(List.of("studentCode", "studentName", "courseCode", "courseTitle", "credits", "percentage", "grade", "gradePoint", "published"));
                Map<String, User> us = new HashMap<>();
                for (User u : repos.users.findAll()) us.put(u.getId(), u);
                for (CourseResult r : repos.results.findAll()) {
                    User u = us.get(r.getStudentId());
                    rows.add(List.of(u == null ? "" : s(u.getCode()), u == null ? "" : u.getFullName(), r.getCourseCode(), r.getCourseTitle(),
                            String.valueOf(r.getCredits()), String.valueOf(r.getPercentage()), s(r.getGradeLetter()),
                            String.valueOf(r.getGradePoint()), String.valueOf(r.isPublished())));
                }
                break;
            default:
                throw new ValidationException("Unknown export type. Use students, teachers, courses or results.");
        }
        audit.log(admin, "DATA_EXPORTED", "Export", entity, (rows.size() - 1) + " rows");
        return Csv.write(rows);
    }

    /**
     * Imports students from CSV. Every row is validated first; if ANY row is
     * invalid nothing is saved and all errors are returned.
     * Columns: studentId,fullName,username,email,password,departmentCode,batch,section
     */
    public JsonObject importStudents(User admin, String csv, boolean dryRun) {
        List<List<String>> rows = Csv.parse(csv == null ? "" : csv);
        if (rows.size() < 2) throw new ValidationException("The CSV needs a header row and at least one data row");
        List<String> header = rows.get(0).stream().map(h -> h.trim().toLowerCase()).collect(java.util.stream.Collectors.toList());
        String[] required = {"studentid", "fullname", "username", "email", "password", "departmentcode"};
        List<String> errors = new ArrayList<>();
        for (String r : required) if (!header.contains(r)) errors.add("Missing column: " + r);
        if (!errors.isEmpty()) throw new ValidationException(errors);

        Map<String, String> deptByCode = new HashMap<>();
        for (Department d : repos.departments.findAll()) deptByCode.put(d.getCode().toUpperCase(), d.getId());
        Set<String> usernames = new HashSet<>();
        Set<String> codes = new HashSet<>();
        for (User u : repos.users.findAll()) usernames.add(u.getUsername().toLowerCase());
        for (Student s : repos.users.findStudents()) if (s.getStudentId() != null) codes.add(s.getStudentId().toLowerCase());

        List<JsonObject> valid = new ArrayList<>();
        for (int i = 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            JsonObject o = new JsonObject();
            for (int c = 0; c < header.size(); c++) o.put(header.get(c), c < row.size() ? row.get(c) : "");
            int line = i + 1;
            String code = o.getString("studentid", ""), user = o.getString("username", ""), email = o.getString("email", "");
            String dept = o.getString("departmentcode", "").toUpperCase();
            if (code.length() < 3) errors.add("Line " + line + ": studentId is too short");
            if (o.getString("fullname", "").length() < 3) errors.add("Line " + line + ": fullName is too short");
            if (!user.matches("^[A-Za-z0-9._-]{3,40}$")) errors.add("Line " + line + ": invalid username");
            if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) errors.add("Line " + line + ": invalid email");
            if (o.getString("password", "").length() < 6) errors.add("Line " + line + ": password must be at least 6 characters");
            if (!deptByCode.containsKey(dept)) errors.add("Line " + line + ": unknown department code " + dept);
            if (!usernames.add(user.toLowerCase())) errors.add("Line " + line + ": username " + user + " already exists");
            if (!codes.add(code.toLowerCase())) errors.add("Line " + line + ": student ID " + code + " already exists");
            valid.add(JsonObject.of("studentId", code, "fullName", o.getString("fullname"), "username", user, "email", email,
                    "password", o.getString("password"), "departmentId", deptByCode.get(dept),
                    "batch", o.getString("batch", ""), "section", o.getString("section", "A")));
        }
        if (!errors.isEmpty()) throw new ValidationException(errors);
        if (!dryRun) {
            for (JsonObject body : valid) users.saveStudent(admin, null, body);
            audit.log(admin, "DATA_IMPORTED", "Student", null, valid.size() + " students imported");
        }
        return JsonObject.of("rows", valid.size(), "imported", dryRun ? 0 : valid.size(), "dryRun", dryRun);
    }

    public int backupNow(User admin) {
        int n = storage.backupAll(repos.fileNames());
        audit.log(admin, "BACKUP_CREATED", "Storage", null, n + " files backed up");
        return n;
    }

    private String deptCode(String id) { return repos.departments.findById(id).map(Department::getCode).orElse(""); }

    private static String s(String v) { return v == null ? "" : v; }
}
