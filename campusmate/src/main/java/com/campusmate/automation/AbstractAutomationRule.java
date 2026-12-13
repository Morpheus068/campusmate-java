package com.campusmate.automation;

import com.campusmate.AppContext;

/**
 * Base class for rules: stores the shared fields and gives access to the
 * services. Subclasses implement only applyTo(Student).
 */
public abstract class AbstractAutomationRule implements AutomationRule {
    private final String id;
    private final String name;
    private final String description;
    protected final AppContext app;

    protected AbstractAutomationRule(AppContext app, String id, String name, String description) {
        this.app = app;
        this.id = id;
        this.name = name;
        this.description = description;
    }

    @Override public String id() { return id; }
    @Override public String name() { return name; }
    @Override public String description() { return description; }
}
