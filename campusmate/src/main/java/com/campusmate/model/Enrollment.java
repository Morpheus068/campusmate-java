package com.campusmate.model;

import com.campusmate.json.JsonObject;
import com.campusmate.model.enums.EnrollmentStatus;
import java.time.LocalDateTime;

/** A student's registration in a course. */
public class Enrollment extends BaseEntity {
    private String studentId;
    private String courseId;
    private String semesterId;
    private EnrollmentStatus status = EnrollmentStatus.PENDING_APPROVAL;
    private LocalDateTime decidedAt;
    private String decidedBy;
    private String note;

    @Override public String idPrefix() { return "ENR"; }

    /** Counts towards the credit load / capacity while pending or enrolled. */
    public boolean isActive() {
        return status == EnrollmentStatus.ENROLLED || status == EnrollmentStatus.PENDING_APPROVAL;
    }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("studentId", studentId).put("courseId", courseId).put("semesterId", semesterId).put("status", status)
         .put("decidedAt", decidedAt).put("decidedBy", decidedBy).put("note", note);
    }

    @Override
    protected void readFields(JsonObject o) {
        studentId = o.getString("studentId");
        courseId = o.getString("courseId");
        semesterId = o.getString("semesterId");
        status = o.getEnum("status", EnrollmentStatus.class, EnrollmentStatus.PENDING_APPROVAL);
        decidedAt = o.getDateTime("decidedAt");
        decidedBy = o.getString("decidedBy");
        note = o.getString("note");
    }

    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public String getCourseId() { return courseId; }
    public void setCourseId(String courseId) { this.courseId = courseId; }
    public String getSemesterId() { return semesterId; }
    public void setSemesterId(String semesterId) { this.semesterId = semesterId; }
    public EnrollmentStatus getStatus() { return status; }
    public void setStatus(EnrollmentStatus status) { this.status = status; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt) { this.decidedAt = decidedAt; }
    public String getDecidedBy() { return decidedBy; }
    public void setDecidedBy(String decidedBy) { this.decidedBy = decidedBy; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
