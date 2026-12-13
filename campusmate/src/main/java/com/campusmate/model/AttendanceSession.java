package com.campusmate.model;

import com.campusmate.json.JsonObject;
import com.campusmate.model.enums.AttendanceStatus;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/** One class meeting with the attendance of every enrolled student (studentId -> status). */
public class AttendanceSession extends BaseEntity {
    private String courseId;
    private LocalDate date;
    private String topic;
    private String takenBy;
    private Map<String, AttendanceStatus> records = new LinkedHashMap<>();

    @Override public String idPrefix() { return "ATT"; }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("courseId", courseId).put("date", date).put("topic", topic).put("takenBy", takenBy).put("records", records);
    }

    @Override
    protected void readFields(JsonObject o) {
        courseId = o.getString("courseId");
        date = o.getDate("date");
        topic = o.getString("topic", "");
        takenBy = o.getString("takenBy");
        records = new LinkedHashMap<>();
        JsonObject r = o.getObject("records");
        for (String key : r.keys()) records.put(key, r.getEnum(key, AttendanceStatus.class, AttendanceStatus.ABSENT));
    }

    public String getCourseId() { return courseId; }
    public void setCourseId(String courseId) { this.courseId = courseId; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }
    public String getTakenBy() { return takenBy; }
    public void setTakenBy(String takenBy) { this.takenBy = takenBy; }
    public Map<String, AttendanceStatus> getRecords() { return records; }
    public void setRecords(Map<String, AttendanceStatus> records) { this.records = records; }
}
