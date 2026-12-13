package com.campusmate.service.grading;

import java.util.List;

/**
 * Strategy interface: different universities use different grading scales.
 * The rest of the app only depends on this interface.
 */
public interface GradingScheme {
    String name();

    Grade gradeFor(double percentage);

    Grade gradeForLetter(String letter);

    List<Grade> scale();
}
