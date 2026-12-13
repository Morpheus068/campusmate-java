package com.campusmate.service.grading;

/** Immutable value object: a letter grade with its grade point. */
public final class Grade {
    private final String letter;
    private final double point;
    private final double minPercent;

    public Grade(String letter, double point, double minPercent) {
        this.letter = letter;
        this.point = point;
        this.minPercent = minPercent;
    }

    public String getLetter() { return letter; }
    public double getPoint() { return point; }
    public double getMinPercent() { return minPercent; }
    public boolean isPassing() { return point > 0; }

    @Override
    public String toString() { return letter + " (" + point + ")"; }
}
