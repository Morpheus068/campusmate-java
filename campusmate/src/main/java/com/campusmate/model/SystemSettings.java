package com.campusmate.model;

import com.campusmate.json.JsonObject;

/** Application-wide settings that an administrator can change. Stored as a single record. */
public class SystemSettings extends BaseEntity {
    private String universityName = "CampusMate University";
    private double maxCredits = 21;
    private double minAttendancePercent = 75;
    private int aiDailyLimit = 50;
    private int aiPerMinuteLimit = 6;
    private int examReminderDays = 7;
    private int assignmentReminderDays = 3;
    private boolean automationEnabled = true;

    @Override public String idPrefix() { return "SET"; }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("universityName", universityName).put("maxCredits", maxCredits)
         .put("minAttendancePercent", minAttendancePercent).put("aiDailyLimit", aiDailyLimit)
         .put("aiPerMinuteLimit", aiPerMinuteLimit).put("examReminderDays", examReminderDays)
         .put("assignmentReminderDays", assignmentReminderDays).put("automationEnabled", automationEnabled);
    }

    @Override
    protected void readFields(JsonObject o) {
        universityName = o.getString("universityName", universityName);
        maxCredits = o.getDouble("maxCredits", maxCredits);
        minAttendancePercent = o.getDouble("minAttendancePercent", minAttendancePercent);
        aiDailyLimit = o.getInt("aiDailyLimit", aiDailyLimit);
        aiPerMinuteLimit = o.getInt("aiPerMinuteLimit", aiPerMinuteLimit);
        examReminderDays = o.getInt("examReminderDays", examReminderDays);
        assignmentReminderDays = o.getInt("assignmentReminderDays", assignmentReminderDays);
        automationEnabled = o.getBoolean("automationEnabled", automationEnabled);
    }

    public String getUniversityName() { return universityName; }
    public void setUniversityName(String universityName) { this.universityName = universityName; }
    public double getMaxCredits() { return maxCredits; }
    public void setMaxCredits(double maxCredits) { this.maxCredits = maxCredits; }
    public double getMinAttendancePercent() { return minAttendancePercent; }
    public void setMinAttendancePercent(double minAttendancePercent) { this.minAttendancePercent = minAttendancePercent; }
    public int getAiDailyLimit() { return aiDailyLimit; }
    public void setAiDailyLimit(int aiDailyLimit) { this.aiDailyLimit = aiDailyLimit; }
    public int getAiPerMinuteLimit() { return aiPerMinuteLimit; }
    public void setAiPerMinuteLimit(int aiPerMinuteLimit) { this.aiPerMinuteLimit = aiPerMinuteLimit; }
    public int getExamReminderDays() { return examReminderDays; }
    public void setExamReminderDays(int examReminderDays) { this.examReminderDays = examReminderDays; }
    public int getAssignmentReminderDays() { return assignmentReminderDays; }
    public void setAssignmentReminderDays(int assignmentReminderDays) { this.assignmentReminderDays = assignmentReminderDays; }
    public boolean isAutomationEnabled() { return automationEnabled; }
    public void setAutomationEnabled(boolean automationEnabled) { this.automationEnabled = automationEnabled; }
}
