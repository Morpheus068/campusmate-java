package com.campusmate.model;

import com.campusmate.json.JsonObject;
import java.time.LocalDateTime;

/** An assignment given in a course. */
public class Assignment extends BaseEntity {
    private String courseId;
    private String title;
    private String description;
    private LocalDateTime deadline;
    private double totalMarks;
    private String attachmentUrl;
    private boolean published = true;
    private String createdBy;

    @Override public String idPrefix() { return "ASG"; }

    public boolean isOverdue() { return deadline != null && deadline.isBefore(LocalDateTime.now()); }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("courseId", courseId).put("title", title).put("description", description).put("deadline", deadline)
         .put("totalMarks", totalMarks).put("attachmentUrl", attachmentUrl).put("published", published)
         .put("createdBy", createdBy);
    }

    @Override
    protected void readFields(JsonObject o) {
        courseId = o.getString("courseId");
        title = o.getString("title");
        description = o.getString("description", "");
        deadline = o.getDateTime("deadline");
        totalMarks = o.getDouble("totalMarks", 0);
        attachmentUrl = o.getString("attachmentUrl");
        published = o.getBoolean("published", true);
        createdBy = o.getString("createdBy");
    }

    public String getCourseId() { return courseId; }
    public void setCourseId(String courseId) { this.courseId = courseId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDateTime getDeadline() { return deadline; }
    public void setDeadline(LocalDateTime deadline) { this.deadline = deadline; }
    public double getTotalMarks() { return totalMarks; }
    public void setTotalMarks(double totalMarks) { this.totalMarks = totalMarks; }
    public String getAttachmentUrl() { return attachmentUrl; }
    public void setAttachmentUrl(String attachmentUrl) { this.attachmentUrl = attachmentUrl; }
    public boolean isPublished() { return published; }
    public void setPublished(boolean published) { this.published = published; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
}
