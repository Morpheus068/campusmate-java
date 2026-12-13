package com.campusmate.model;

import com.campusmate.json.JsonObject;
import com.campusmate.model.enums.AssignmentStatus;
import java.time.LocalDateTime;

/** One student's progress / submission for one assignment. */
public class AssignmentProgress extends BaseEntity {
    private String assignmentId;
    private String studentId;
    private AssignmentStatus status = AssignmentStatus.NOT_STARTED;
    private String submissionText;
    private LocalDateTime submittedAt;

    @Override public String idPrefix() { return "APG"; }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("assignmentId", assignmentId).put("studentId", studentId).put("status", status)
         .put("submissionText", submissionText).put("submittedAt", submittedAt);
    }

    @Override
    protected void readFields(JsonObject o) {
        assignmentId = o.getString("assignmentId");
        studentId = o.getString("studentId");
        status = o.getEnum("status", AssignmentStatus.class, AssignmentStatus.NOT_STARTED);
        submissionText = o.getString("submissionText");
        submittedAt = o.getDateTime("submittedAt");
    }

    public String getAssignmentId() { return assignmentId; }
    public void setAssignmentId(String assignmentId) { this.assignmentId = assignmentId; }
    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public AssignmentStatus getStatus() { return status; }
    public void setStatus(AssignmentStatus status) { this.status = status; }
    public String getSubmissionText() { return submissionText; }
    public void setSubmissionText(String submissionText) { this.submissionText = submissionText; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
}
