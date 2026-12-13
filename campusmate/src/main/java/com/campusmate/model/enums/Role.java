package com.campusmate.model.enums;

import java.util.List;

/**
 * The three user roles. An enum can have fields, a constructor and methods
 * just like a class - here every role carries its permission list.
 */
public enum Role {
    STUDENT("Student", List.of(
            "dashboard.view", "courses.browse", "enrollment.request", "attendance.view.own",
            "exams.view", "assignments.view", "results.view.own", "cgpa.plan",
            "announcements.view", "reminders.manage", "teacher.evaluate", "ai.chat")),
    TEACHER("Teacher", List.of(
            "dashboard.view", "courses.view.assigned", "students.view.assigned", "attendance.record",
            "assignments.manage", "exams.manage", "marks.enter", "marks.submit",
            "announcements.publish.course", "reminders.manage", "ai.chat")),
    ADMIN("Administrator", List.of(
            "dashboard.view", "users.manage", "academic.structure.manage", "courses.manage",
            "enrollments.manage", "routines.manage", "marks.approve", "results.publish",
            "announcements.manage", "settings.manage", "audit.view", "data.import.export",
            "automation.run", "reminders.manage", "ai.chat"));

    private final String label;
    private final List<String> permissions;

    Role(String label, List<String> permissions) {
        this.label = label;
        this.permissions = permissions;
    }

    public String getLabel() { return label; }

    public List<String> getPermissions() { return permissions; }

    public boolean can(String permission) { return permissions.contains(permission); }
}
