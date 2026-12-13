package com.campusmate.automation;

import com.campusmate.AppContext;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Student;
import com.campusmate.model.enums.NotificationType;
import java.time.LocalDate;

/** Warns a student (once a week per course) when attendance is below the minimum. */
public class LowAttendanceRule extends AbstractAutomationRule {

    public LowAttendanceRule(AppContext app) {
        super(app, "attendance-warning", "Attendance warnings",
                "Sends a weekly warning for every course where your attendance is below the minimum.");
    }

    @Override
    public int applyTo(Student student) {
        int created = 0;
        String week = LocalDate.now().getYear() + "-W" + LocalDate.now().get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        for (JsonObject c : app.attendance.summaryForStudent(student)) {
            if (!c.getBoolean("belowMinimum", false)) continue;
            String msg = "Attendance in " + c.getString("code") + " is " + c.getString("percent") + "% (minimum " + c.getString("minimum")
                    + "%). Attend the next " + c.getInt("classesNeeded", 0) + " classes in a row to recover.";
            if (app.notifications.notifyOnce(student.getId(), NotificationType.ATTENDANCE_WARNING,
                    "Low attendance: " + c.getString("code"), msg, "#/student/attendance",
                    "auto-att:" + c.getString("courseId") + ":" + week)) created++;
        }
        return created;
    }
}
