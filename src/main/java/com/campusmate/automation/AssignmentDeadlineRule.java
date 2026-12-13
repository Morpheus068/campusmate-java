package com.campusmate.automation;

import com.campusmate.AppContext;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Student;
import com.campusmate.model.enums.ReminderCategory;
import com.campusmate.model.enums.ReminderSource;
import java.time.LocalDateTime;

/** Creates an ASSIGNMENT reminder 12 hours before each pending deadline. */
public class AssignmentDeadlineRule extends AbstractAutomationRule {

    public AssignmentDeadlineRule(AppContext app) {
        super(app, "assignment-deadlines", "Assignment deadlines",
                "Adds a reminder 12 hours before every assignment you have not submitted yet.");
    }

    @Override
    public int applyTo(Student student) {
        int days = app.settings.get().getAssignmentReminderDays();
        int created = 0;
        LocalDateTime now = LocalDateTime.now();
        for (JsonObject a : app.assignments.pendingForStudent(student)) {
            LocalDateTime deadline = a.getDateTime("deadline");
            if (deadline.isBefore(now) || deadline.isAfter(now.plusDays(days))) continue;
            LocalDateTime due = deadline.minusHours(12);
            if (due.isBefore(now)) due = now.plusMinutes(15).withSecond(0).withNano(0);
            if (app.reminders.createOnce(student.getId(), "Finish: " + a.getString("title"),
                    a.getString("courseCode") + " assignment due " + deadline.toString().replace('T', ' '),
                    ReminderCategory.ASSIGNMENT, due, ReminderSource.AUTOMATION, "asg:" + a.getString("id")) != null) created++;
        }
        return created;
    }
}
