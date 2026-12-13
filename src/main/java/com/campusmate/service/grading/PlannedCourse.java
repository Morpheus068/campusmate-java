package com.campusmate.service.grading;

/** A hypothetical course used by the CGPA planner. */
public class PlannedCourse implements CreditBearing {
    private final String title;
    private final double credits;
    private final Grade grade;

    public PlannedCourse(String title, double credits, Grade grade) {
        this.title = title;
        this.credits = credits;
        this.grade = grade;
    }

    public String getTitle() { return title; }
    public Grade getGrade() { return grade; }

    @Override public double getCredits() { return credits; }
    @Override public double getGradePoint() { return grade.getPoint(); }
}
