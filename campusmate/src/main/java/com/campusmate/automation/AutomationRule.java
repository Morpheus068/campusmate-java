package com.campusmate.automation;

import com.campusmate.model.Student;

/**
 * One automatic job that helps students without them doing anything
 * (e.g. "make a reminder for every upcoming exam").
 * Works without any AI key - it is plain Java logic.
 */
public interface AutomationRule {
    String id();

    String name();

    String description();

    /** Runs the rule for one student and returns how many items were created. */
    int applyTo(Student student);
}
