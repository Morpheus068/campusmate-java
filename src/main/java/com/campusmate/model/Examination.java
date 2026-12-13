package com.campusmate.model;

import com.campusmate.json.JsonObject;
import com.campusmate.model.enums.ExamType;
import java.time.LocalDate;
import java.time.LocalTime;

/** A scheduled examination of a course. */
public class Examination extends BaseEntity {
    private String courseId;
    private ExamType type = ExamType.QUIZ;
    private String title;
    private LocalDate date;
    private LocalTime startTime;
    private LocalTime endTime;
    private String venue;
    private double totalMarks;
    private String instructions;
    private boolean published;
    private String createdBy;

    @Override public String idPrefix() { return "EXM"; }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("courseId", courseId).put("type", type).put("title", title).put("date", date)
         .put("startTime", startTime).put("endTime", endTime).put("venue", venue).put("totalMarks", totalMarks)
         .put("instructions", instructions).put("published", published).put("createdBy", createdBy);
    }

    @Override
    protected void readFields(JsonObject o) {
        courseId = o.getString("courseId");
        type = o.getEnum("type", ExamType.class, ExamType.QUIZ);
        title = o.getString("title");
        date = o.getDate("date");
        startTime = o.getTime("startTime");
        endTime = o.getTime("endTime");
        venue = o.getString("venue");
        totalMarks = o.getDouble("totalMarks", 0);
        instructions = o.getString("instructions", "");
        published = o.getBoolean("published", false);
        createdBy = o.getString("createdBy");
    }

    public String getCourseId() { return courseId; }
    public void setCourseId(String courseId) { this.courseId = courseId; }
    public ExamType getType() { return type; }
    public void setType(ExamType type) { this.type = type; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
    public String getVenue() { return venue; }
    public void setVenue(String venue) { this.venue = venue; }
    public double getTotalMarks() { return totalMarks; }
    public void setTotalMarks(double totalMarks) { this.totalMarks = totalMarks; }
    public String getInstructions() { return instructions; }
    public void setInstructions(String instructions) { this.instructions = instructions; }
    public boolean isPublished() { return published; }
    public void setPublished(boolean published) { this.published = published; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
}
