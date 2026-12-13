package com.campusmate.model;

import com.campusmate.json.JsonObject;
import com.campusmate.model.enums.Role;

/** A student. Inherits login data from User and adds academic placement. */
public class Student extends User {

    private String studentId;
    private String departmentId;
    private String programId;
    private String batch;
    private String section;
    private String semesterId;
    private int semesterNumber = 1;

    @Override
    public Role getRole() { return Role.STUDENT; }

    @Override
    public String getCode() { return studentId; }

    @Override
    public String getDisplayTitle() {
        return "Student · Batch " + (batch == null ? "-" : batch) + " · Section " + (section == null ? "-" : section);
    }

    @Override
    protected void writeProfile(JsonObject o) {
        o.put("studentId", studentId);
        o.put("departmentId", departmentId);
        o.put("programId", programId);
        o.put("batch", batch);
        o.put("section", section);
        o.put("semesterId", semesterId);
        o.put("semesterNumber", semesterNumber);
    }

    @Override
    protected void readProfile(JsonObject o) {
        studentId = o.getString("studentId");
        departmentId = o.getString("departmentId");
        programId = o.getString("programId");
        batch = o.getString("batch");
        section = o.getString("section");
        semesterId = o.getString("semesterId");
        semesterNumber = o.getInt("semesterNumber", 1);
    }

    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public String getDepartmentId() { return departmentId; }
    public void setDepartmentId(String departmentId) { this.departmentId = departmentId; }
    public String getProgramId() { return programId; }
    public void setProgramId(String programId) { this.programId = programId; }
    public String getBatch() { return batch; }
    public void setBatch(String batch) { this.batch = batch; }
    public String getSection() { return section; }
    public void setSection(String section) { this.section = section; }
    public String getSemesterId() { return semesterId; }
    public void setSemesterId(String semesterId) { this.semesterId = semesterId; }
    public int getSemesterNumber() { return semesterNumber; }
    public void setSemesterNumber(int semesterNumber) { this.semesterNumber = semesterNumber; }
}
