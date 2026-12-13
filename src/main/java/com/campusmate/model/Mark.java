package com.campusmate.model;

import com.campusmate.json.JsonObject;
import com.campusmate.model.enums.MarkComponent;
import com.campusmate.model.enums.MarkStatus;
import java.time.LocalDateTime;

/**
 * One mark of one student for one assessment (e.g. "Quiz 1" of CSE-221).
 * Goes through DRAFT -> SUBMITTED -> APPROVED -> PUBLISHED.
 */
public class Mark extends BaseEntity {
    private String courseId;
    private String studentId;
    private MarkComponent component = MarkComponent.QUIZ;
    private String title;
    private double obtained;
    private double total;
    private MarkStatus status = MarkStatus.DRAFT;
    private String enteredBy;
    private String approvedBy;
    private LocalDateTime publishedAt;

    @Override public String idPrefix() { return "MRK"; }

    /** Marks with the same course + component + title belong to one assessment. */
    public String groupKey() { return courseId + "|" + component + "|" + title; }

    public double getPercentage() { return total <= 0 ? 0 : obtained * 100.0 / total; }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("courseId", courseId).put("studentId", studentId).put("component", component).put("title", title)
         .put("obtained", obtained).put("total", total).put("status", status).put("enteredBy", enteredBy)
         .put("approvedBy", approvedBy).put("publishedAt", publishedAt);
    }

    @Override
    protected void readFields(JsonObject o) {
        courseId = o.getString("courseId");
        studentId = o.getString("studentId");
        component = o.getEnum("component", MarkComponent.class, MarkComponent.QUIZ);
        title = o.getString("title");
        obtained = o.getDouble("obtained", 0);
        total = o.getDouble("total", 0);
        status = o.getEnum("status", MarkStatus.class, MarkStatus.DRAFT);
        enteredBy = o.getString("enteredBy");
        approvedBy = o.getString("approvedBy");
        publishedAt = o.getDateTime("publishedAt");
    }

    public String getCourseId() { return courseId; }
    public void setCourseId(String courseId) { this.courseId = courseId; }
    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public MarkComponent getComponent() { return component; }
    public void setComponent(MarkComponent component) { this.component = component; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public double getObtained() { return obtained; }
    public void setObtained(double obtained) { this.obtained = obtained; }
    public double getTotal() { return total; }
    public void setTotal(double total) { this.total = total; }
    public MarkStatus getStatus() { return status; }
    public void setStatus(MarkStatus status) { this.status = status; }
    public String getEnteredBy() { return enteredBy; }
    public void setEnteredBy(String enteredBy) { this.enteredBy = enteredBy; }
    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
}
