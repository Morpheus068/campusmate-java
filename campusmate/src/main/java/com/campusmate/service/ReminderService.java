package com.campusmate.service;

import com.campusmate.exception.NotFoundException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Reminder;
import com.campusmate.model.User;
import com.campusmate.model.enums.ReminderCategory;
import com.campusmate.model.enums.ReminderSource;
import com.campusmate.repository.Repositories;
import com.campusmate.util.Validator;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** Personal reminders (manual, automation-generated or AI-generated). */
public class ReminderService {
    private final Repositories repos;

    public ReminderService(Repositories repos) { this.repos = repos; }

    public List<JsonObject> listFor(User user, boolean includeCompleted) {
        return repos.reminders.findWhere(r -> user.getId().equals(r.getUserId()) && (includeCompleted || !r.isCompleted())).stream()
                .sorted(Comparator.comparing(Reminder::isCompleted)
                        .thenComparing(r -> r.getDueAt() == null ? LocalDateTime.MAX : r.getDueAt()))
                .map(Reminder::toApiJson).collect(Collectors.toList());
    }

    public Reminder create(User user, JsonObject body, ReminderSource source) {
        Reminder r = new Reminder();
        r.setUserId(user.getId());
        r.setSource(source);
        apply(r, body);
        return repos.reminders.save(r);
    }

    /** Used by automation/AI: creates the reminder only once per sourceKey. Returns null if it already exists. */
    public Reminder createOnce(String userId, String title, String notes, ReminderCategory category, LocalDateTime dueAt,
                               ReminderSource source, String sourceKey) {
        if (repos.reminders.findFirst(r -> userId.equals(r.getUserId()) && sourceKey.equals(r.getSourceKey())).isPresent()) return null;
        Reminder r = new Reminder();
        r.setUserId(userId); r.setTitle(title); r.setNotes(notes); r.setCategory(category); r.setDueAt(dueAt);
        r.setSource(source); r.setSourceKey(sourceKey);
        return repos.reminders.save(r);
    }

    public Reminder update(User user, String id, JsonObject body) {
        Reminder r = own(user, id);
        apply(r, body);
        return repos.reminders.save(r);
    }

    public Reminder toggle(User user, String id) {
        Reminder r = own(user, id);
        r.setCompleted(!r.isCompleted());
        return repos.reminders.save(r);
    }

    public void delete(User user, String id) {
        own(user, id);
        repos.reminders.deleteById(id);
    }

    private Reminder own(User user, String id) {
        return repos.reminders.findById(id).filter(r -> user.getId().equals(r.getUserId()))
                .orElseThrow(() -> new NotFoundException("Reminder"));
    }

    private void apply(Reminder r, JsonObject body) {
        Validator v = new Validator(body);
        String title = v.requiredString("title", 2, 150);
        String notes = v.optionalString("notes", 2000);
        ReminderCategory cat = v.optionalEnum("category", ReminderCategory.class, ReminderCategory.PERSONAL);
        LocalDateTime due = v.optionalDateTime("dueAt");
        v.throwIfInvalid();
        r.setTitle(title); r.setNotes(notes == null ? "" : notes); r.setCategory(cat); r.setDueAt(due);
        if (body.has("completed")) r.setCompleted(body.getBoolean("completed", false));
    }
}
