package com.campusmate.automation;

import com.campusmate.AppContext;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Student;
import com.campusmate.model.enums.NotificationType;

/** Notifies the student once if an assignment passed its deadline without submission. */
public class OverdueAssignmentRule extends AbstractAutomationRule {

    public OverdueAssignmentRule(AppContext app) {
        super(app, "overdue-assignments", "Overdue assignment alerts",
                "Tells you once when an assignment deadline has passed and you have not submitted.");
    }

    @Override
    public int applyTo(Student student) {
        int created = 0;
        for (JsonObject a : app.assignments.pendingForStudent(student)) {
            if (!a.getBoolean("overdue", false)) continue;
            if (app.notifications.notifyOnce(student.getId(), NotificationType.ASSIGNMENT_DEADLINE_CHANGED,
                    "Overdue: " + a.getString("title"), a.getString("courseCode") + " deadline has passed. Contact your teacher if you still want to submit.",
                    "#/student/assignments", "overdue:" + a.getString("id"))) created++;
        }
        return created;
    }
}
