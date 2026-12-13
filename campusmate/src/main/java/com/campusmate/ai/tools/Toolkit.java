package com.campusmate.ai.tools;

import com.campusmate.model.enums.Role;
import java.util.List;

/** A group of tools for one role. StudentToolkit, TeacherToolkit and AdminToolkit implement it. */
public interface Toolkit {
    Role role();

    List<AITool> tools();
}
