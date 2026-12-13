package com.campusmate.model;

import com.campusmate.json.JsonObject;

/** An academic department, e.g. Computer Science and Engineering. */
public class Department extends BaseEntity {
    private String code;
    private String name;
    private String faculty;

    @Override public String idPrefix() { return "DEP"; }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("code", code).put("name", name).put("faculty", faculty);
    }

    @Override
    protected void readFields(JsonObject o) {
        code = o.getString("code");
        name = o.getString("name");
        faculty = o.getString("faculty");
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getFaculty() { return faculty; }
    public void setFaculty(String faculty) { this.faculty = faculty; }
}
