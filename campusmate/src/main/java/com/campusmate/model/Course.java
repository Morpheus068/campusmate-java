package com.campusmate.model;

import com.campusmate.json.JsonObject;
import com.campusmate.model.enums.EnrollmentPolicy;
import java.util.ArrayList;
import java.util.List;

/** A course offering in a semester, including its weekly routine. */
public class Course extends BaseEntity {
    private String code;
    private String title;
    private String description;
    private double credits;
    private String departmentId;
    private String semesterId;
    private String teacherId;
    private String section;
    private int capacity = 40;
    private EnrollmentPolicy policy = EnrollmentPolicy.OPEN;
    private List<String> prerequisites = new ArrayList<>();
    private List<ClassSlot> slots = new ArrayList<>();

    @Override public String idPrefix() { return "CRS"; }

    /** Does any class of this course clash with any class of the other course? */
    public boolean conflictsWith(Course other) {
        for (ClassSlot a : slots) for (ClassSlot b : other.slots) if (a.overlaps(b)) return true;
        return false;
    }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("code", code).put("title", title).put("description", description).put("credits", credits)
         .put("departmentId", departmentId).put("semesterId", semesterId).put("teacherId", teacherId)
         .put("section", section).put("capacity", capacity).put("policy", policy)
         .put("prerequisites", prerequisites).put("slots", slots);
    }

    @Override
    protected void readFields(JsonObject o) {
        code = o.getString("code");
        title = o.getString("title");
        description = o.getString("description", "");
        credits = o.getDouble("credits", 3.0);
        departmentId = o.getString("departmentId");
        semesterId = o.getString("semesterId");
        teacherId = o.getString("teacherId");
        section = o.getString("section", "A");
        capacity = o.getInt("capacity", 40);
        policy = o.getEnum("policy", EnrollmentPolicy.class, EnrollmentPolicy.OPEN);
        prerequisites = o.getStringList("prerequisites");
        slots = new ArrayList<>();
        for (JsonObject s : o.getObjectList("slots")) slots.add(ClassSlot.fromJson(s));
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public double getCredits() { return credits; }
    public void setCredits(double credits) { this.credits = credits; }
    public String getDepartmentId() { return departmentId; }
    public void setDepartmentId(String departmentId) { this.departmentId = departmentId; }
    public String getSemesterId() { return semesterId; }
    public void setSemesterId(String semesterId) { this.semesterId = semesterId; }
    public String getTeacherId() { return teacherId; }
    public void setTeacherId(String teacherId) { this.teacherId = teacherId; }
    public String getSection() { return section; }
    public void setSection(String section) { this.section = section; }
    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }
    public EnrollmentPolicy getPolicy() { return policy; }
    public void setPolicy(EnrollmentPolicy policy) { this.policy = policy; }
    public List<String> getPrerequisites() { return prerequisites; }
    public void setPrerequisites(List<String> prerequisites) { this.prerequisites = prerequisites; }
    public List<ClassSlot> getSlots() { return slots; }
    public void setSlots(List<ClassSlot> slots) { this.slots = slots; }
}
