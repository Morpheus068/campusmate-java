package com.campusmate.model;

import com.campusmate.json.JsonObject;
import java.time.LocalDate;

/** An academic term, e.g. "Fall 2026", with its enrollment window. */
public class Semester extends BaseEntity {
    private String name;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean current;
    private LocalDate enrollmentStart;
    private LocalDate enrollmentEnd;

    @Override public String idPrefix() { return "SEM"; }

    /** Business rule: is the enrollment window open on the given day? */
    public boolean isEnrollmentOpenOn(LocalDate day) {
        if (enrollmentStart != null && day.isBefore(enrollmentStart)) return false;
        if (enrollmentEnd != null && day.isAfter(enrollmentEnd)) return false;
        return true;
    }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("name", name).put("startDate", startDate).put("endDate", endDate).put("current", current)
         .put("enrollmentStart", enrollmentStart).put("enrollmentEnd", enrollmentEnd);
    }

    @Override
    protected void readFields(JsonObject o) {
        name = o.getString("name");
        startDate = o.getDate("startDate");
        endDate = o.getDate("endDate");
        current = o.getBoolean("current", false);
        enrollmentStart = o.getDate("enrollmentStart");
        enrollmentEnd = o.getDate("enrollmentEnd");
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public boolean isCurrent() { return current; }
    public void setCurrent(boolean current) { this.current = current; }
    public LocalDate getEnrollmentStart() { return enrollmentStart; }
    public void setEnrollmentStart(LocalDate enrollmentStart) { this.enrollmentStart = enrollmentStart; }
    public LocalDate getEnrollmentEnd() { return enrollmentEnd; }
    public void setEnrollmentEnd(LocalDate enrollmentEnd) { this.enrollmentEnd = enrollmentEnd; }
}
