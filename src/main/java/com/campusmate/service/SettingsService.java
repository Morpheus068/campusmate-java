package com.campusmate.service;

import com.campusmate.json.JsonObject;
import com.campusmate.model.SystemSettings;
import com.campusmate.model.User;
import com.campusmate.repository.Repositories;
import com.campusmate.util.Validator;

/** Reads and updates the single SystemSettings record. */
public class SettingsService {
    private final Repositories repos;
    private final AuditService audit;

    public SettingsService(Repositories repos, AuditService audit) {
        this.repos = repos;
        this.audit = audit;
    }

    public SystemSettings get() {
        return repos.settings.findAll().stream().findFirst().orElseGet(() -> repos.settings.save(new SystemSettings()));
    }

    public SystemSettings update(User admin, JsonObject body) {
        Validator v = new Validator(body);
        SystemSettings s = get();
        String name = v.requiredString("universityName", 3, 120);
        double maxCredits = v.requiredDouble("maxCredits", 3, 40);
        double minAtt = v.requiredDouble("minAttendancePercent", 0, 100);
        int aiDaily = v.requiredInt("aiDailyLimit", 0, 10000);
        int aiMinute = v.requiredInt("aiPerMinuteLimit", 1, 120);
        int examDays = v.requiredInt("examReminderDays", 0, 60);
        int asgDays = v.requiredInt("assignmentReminderDays", 0, 60);
        v.throwIfInvalid();
        s.setUniversityName(name);
        s.setMaxCredits(maxCredits);
        s.setMinAttendancePercent(minAtt);
        s.setAiDailyLimit(aiDaily);
        s.setAiPerMinuteLimit(aiMinute);
        s.setExamReminderDays(examDays);
        s.setAssignmentReminderDays(asgDays);
        s.setAutomationEnabled(body.getBoolean("automationEnabled", s.isAutomationEnabled()));
        repos.settings.save(s);
        audit.log(admin, "SETTINGS_UPDATED", "Settings", s.getId(), "System settings changed");
        return s;
    }
}
