package com.campusmate.automation;

import com.campusmate.AppContext;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Student;
import com.campusmate.model.enums.ReminderCategory;
import com.campusmate.model.enums.ReminderSource;
import java.time.LocalDateTime;

/** Creates an EXAM reminder the evening before every upcoming exam. */
public class ExamReminderRule extends AbstractAutomationRule {

    public ExamReminderRule(AppContext app) {
        super(app, "exam-reminders", "Exam reminders",
                "Adds a reminder the evening before each published exam in the next few days.");
    }

    @Override
    public int applyTo(Student student) {
        int days = app.settings.get().getExamReminderDays();
        int created = 0;
        for (JsonObject exam : app.exams.forStudent(student, true)) {
            if (exam.getInt("daysLeft", 999) > days) continue;
            LocalDateTime due = exam.getDate("date").minusDays(1).atTime(20, 0);
            if (due.isBefore(LocalDateTime.now())) due = LocalDateTime.now().plusMinutes(30).withSecond(0).withNano(0);
            String title = "Prepare for " + exam.getString("courseCode") + " " + exam.getString("type").replace('_', ' ').toLowerCase();
            String notes = exam.getString("title") + " on " + exam.getString("date") + " at " + exam.getString("startTime")
                    + ", " + exam.getString("venue") + ". " + exam.getString("instructions", "");
            if (app.reminders.createOnce(student.getId(), title, notes, ReminderCategory.EXAM, due,
                    ReminderSource.AUTOMATION, "exam:" + exam.getString("id")) != null) created++;
        }
        return created;
    }
}
