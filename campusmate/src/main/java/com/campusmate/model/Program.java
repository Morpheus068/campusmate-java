package com.campusmate.model;

import com.campusmate.json.JsonObject;

/** A degree program, e.g. B.Sc. in CSE. */
public class Program extends BaseEntity {
    private String code;
    private String name;
    private String departmentId;
    private int totalCredits;

    @Override public String idPrefix() { return "PRG"; }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("code", code).put("name", name).put("departmentId", departmentId).put("totalCredits", totalCredits);
    }

    @Override
    protected void readFields(JsonObject o) {
        code = o.getString("code");
        name = o.getString("name");
        departmentId = o.getString("departmentId");
        totalCredits = o.getInt("totalCredits", 0);
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDepartmentId() { return departmentId; }
    public void setDepartmentId(String departmentId) { this.departmentId = departmentId; }
    public int getTotalCredits() { return totalCredits; }
    public void setTotalCredits(int totalCredits) { this.totalCredits = totalCredits; }
}
