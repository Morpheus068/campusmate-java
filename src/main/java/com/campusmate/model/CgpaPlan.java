package com.campusmate.model;

import com.campusmate.json.JsonObject;
import java.util.ArrayList;
import java.util.List;

/** A saved "what-if" CGPA scenario. It never touches official results. */
public class CgpaPlan extends BaseEntity {
    private String studentId;
    private String name;
    private List<JsonObject> entries = new ArrayList<>();
    private double projectedGpa;
    private double projectedCgpa;

    @Override public String idPrefix() { return "PLN"; }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("studentId", studentId).put("name", name).put("entries", entries)
         .put("projectedGpa", projectedGpa).put("projectedCgpa", projectedCgpa);
    }

    @Override
    protected void readFields(JsonObject o) {
        studentId = o.getString("studentId");
        name = o.getString("name");
        entries = o.getObjectList("entries");
        projectedGpa = o.getDouble("projectedGpa", 0);
        projectedCgpa = o.getDouble("projectedCgpa", 0);
    }

    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public List<JsonObject> getEntries() { return entries; }
    public void setEntries(List<JsonObject> entries) { this.entries = entries; }
    public double getProjectedGpa() { return projectedGpa; }
    public void setProjectedGpa(double projectedGpa) { this.projectedGpa = projectedGpa; }
    public double getProjectedCgpa() { return projectedCgpa; }
    public void setProjectedCgpa(double projectedCgpa) { this.projectedCgpa = projectedCgpa; }
}
