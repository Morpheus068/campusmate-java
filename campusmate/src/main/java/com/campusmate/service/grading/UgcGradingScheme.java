package com.campusmate.service.grading;

import java.util.List;

/** The UGC Bangladesh uniform grading system used by most private universities. */
public class UgcGradingScheme implements GradingScheme {

    private static final List<Grade> SCALE = List.of(
            new Grade("A+", 4.00, 80), new Grade("A", 3.75, 75), new Grade("A-", 3.50, 70),
            new Grade("B+", 3.25, 65), new Grade("B", 3.00, 60), new Grade("B-", 2.75, 55),
            new Grade("C+", 2.50, 50), new Grade("C", 2.25, 45), new Grade("D", 2.00, 40),
            new Grade("F", 0.00, 0));

    @Override
    public String name() { return "UGC Bangladesh uniform grading"; }

    @Override
    public Grade gradeFor(double percentage) {
        for (Grade g : SCALE) if (percentage >= g.getMinPercent()) return g;
        return SCALE.get(SCALE.size() - 1);
    }

    @Override
    public Grade gradeForLetter(String letter) {
        for (Grade g : SCALE) if (g.getLetter().equalsIgnoreCase(letter == null ? "" : letter.trim())) return g;
        return null;
    }

    @Override
    public List<Grade> scale() { return SCALE; }
}
