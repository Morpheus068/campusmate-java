package com.campusmate.model;

import com.campusmate.json.JsonObject;
import com.campusmate.model.enums.Role;

/** A teacher (faculty member). */
public class Teacher extends User {

    private String employeeId;
    private String departmentId;
    private String designation;
    private String office;

    @Override
    public Role getRole() { return Role.TEACHER; }

    @Override
    public String getCode() { return employeeId; }

    @Override
    public String getDisplayTitle() { return designation == null ? "Teacher" : designation; }

    @Override
    protected void writeProfile(JsonObject o) {
        o.put("employeeId", employeeId);
        o.put("departmentId", departmentId);
        o.put("designation", designation);
        o.put("office", office);
    }

    @Override
    protected void readProfile(JsonObject o) {
        employeeId = o.getString("employeeId");
        departmentId = o.getString("departmentId");
        designation = o.getString("designation");
        office = o.getString("office");
    }

    public String getEmployeeId() { return employeeId; }
    public void setEmployeeId(String employeeId) { this.employeeId = employeeId; }
    public String getDepartmentId() { return departmentId; }
    public void setDepartmentId(String departmentId) { this.departmentId = departmentId; }
    public String getDesignation() { return designation; }
    public void setDesignation(String designation) { this.designation = designation; }
    public String getOffice() { return office; }
    public void setOffice(String office) { this.office = office; }
}
