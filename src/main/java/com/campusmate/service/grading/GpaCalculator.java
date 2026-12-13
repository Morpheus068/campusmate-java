package com.campusmate.service.grading;

import java.util.Collection;

/** Credit-weighted GPA / CGPA calculation. Works with any CreditBearing items (polymorphism). */
public final class GpaCalculator {

    private GpaCalculator() { }

    public static double gpa(Collection<? extends CreditBearing> items) {
        double credits = 0;
        double points = 0;
        for (CreditBearing c : items) {
            credits += c.getCredits();
            points += c.getCredits() * c.getGradePoint();
        }
        return credits == 0 ? 0 : round2(points / credits);
    }

    public static double totalCredits(Collection<? extends CreditBearing> items) {
        double credits = 0;
        for (CreditBearing c : items) credits += c.getCredits();
        return credits;
    }

    /** Credits that count as earned (passing grades only). */
    public static double earnedCredits(Collection<? extends CreditBearing> items) {
        double credits = 0;
        for (CreditBearing c : items) if (c.getGradePoint() > 0) credits += c.getCredits();
        return credits;
    }

    public static double round2(double v) { return Math.round(v * 100.0) / 100.0; }
}
