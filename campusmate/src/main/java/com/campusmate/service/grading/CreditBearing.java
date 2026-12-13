package com.campusmate.service.grading;

/**
 * Anything that has credit hours and a grade point can take part in a GPA
 * calculation: official CourseResults and hypothetical PlannedCourses alike.
 */
public interface CreditBearing {
    double getCredits();

    double getGradePoint();
}
