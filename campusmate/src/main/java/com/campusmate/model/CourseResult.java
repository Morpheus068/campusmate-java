package com.campusmate.model;

import com.campusmate.json.JsonObject;
import java.time.LocalDateTime;

/** The final, official grade of a student in a course. */
public class CourseResult extends BaseEntity implements com.campusmate.service.grading.CreditBearing {
    private String courseId;
    private String studentId;
    private String semesterId;
    private String courseCode;
    private String courseTitle;
    private double credits;
    private double percentage;
    private String gradeLetter;
    private double gradePoint;
    private boolean published;
    private LocalDateTime publishedAt;

    @Override public String idPrefix() { return "RES"; }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("courseId", courseId).put("studentId", studentId).put("semesterId", semesterId)
         .put("courseCode", courseCode).put("courseTitle", courseTitle).put("credits", credits)
         .put("percentage", percentage).put("gradeLetter", gradeLetter).put("gradePoint", gradePoint)
         .put("published", published).put("publishedAt", publishedAt);
    }

    @Override
    protected void readFields(JsonObject o) {
        courseId = o.getString("courseId");
        studentId = o.getString("studentId");
        semesterId = o.getString("semesterId");
        courseCode = o.getString("courseCode");
        courseTitle = o.getString("courseTitle");
        credits = o.getDouble("credits", 0);
        percentage = o.getDouble("percentage", 0);
        gradeLetter = o.getString("gradeLetter");
        gradePoint = o.getDouble("gradePoint", 0);
        published = o.getBoolean("published", false);
        publishedAt = o.getDateTime("publishedAt");
    }

    public String getCourseId() { return courseId; }
    public void setCourseId(String courseId) { this.courseId = courseId; }
    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public String getSemesterId() { return semesterId; }
    public void setSemesterId(String semesterId) { this.semesterId = semesterId; }
    public String getCourseCode() { return courseCode; }
    public void setCourseCode(String courseCode) { this.courseCode = courseCode; }
    public String getCourseTitle() { return courseTitle; }
    public void setCourseTitle(String courseTitle) { this.courseTitle = courseTitle; }
    public double getCredits() { return credits; }
    public void setCredits(double credits) { this.credits = credits; }
    public double getPercentage() { return percentage; }
    public void setPercentage(double percentage) { this.percentage = percentage; }
    public String getGradeLetter() { return gradeLetter; }
    public void setGradeLetter(String gradeLetter) { this.gradeLetter = gradeLetter; }
    public double getGradePoint() { return gradePoint; }
    public void setGradePoint(double gradePoint) { this.gradePoint = gradePoint; }
    public boolean isPublished() { return published; }
    public void setPublished(boolean published) { this.published = published; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
}
