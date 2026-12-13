package com.campusmate.model;

import com.campusmate.json.JsonObject;

/** A student's anonymous feedback about a teacher in a course. */
public class TeacherEvaluation extends BaseEntity {
    private String studentId;
    private String teacherId;
    private String courseId;
    private int rating;
    private String comment;

    @Override public String idPrefix() { return "TEV"; }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("studentId", studentId).put("teacherId", teacherId).put("courseId", courseId)
         .put("rating", rating).put("comment", comment);
    }

    @Override
    protected void readFields(JsonObject o) {
        studentId = o.getString("studentId");
        teacherId = o.getString("teacherId");
        courseId = o.getString("courseId");
        rating = o.getInt("rating", 0);
        comment = o.getString("comment", "");
    }

    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public String getTeacherId() { return teacherId; }
    public void setTeacherId(String teacherId) { this.teacherId = teacherId; }
    public String getCourseId() { return courseId; }
    public void setCourseId(String courseId) { this.courseId = courseId; }
    public int getRating() { return rating; }
    public void setRating(int rating) { this.rating = rating; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
