package com.campusmate.ai.tools;

import com.campusmate.model.User;
import com.campusmate.model.enums.Role;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Knows which tools each role may use. A student can never reach a teacher tool. */
public class ToolRegistry {
    private final Map<Role, List<AITool>> byRole = new EnumMap<>(Role.class);

    public void register(Toolkit kit) {
        byRole.computeIfAbsent(kit.role(), r -> new ArrayList<>()).addAll(kit.tools());
    }

    public List<AITool> toolsFor(User user) { return byRole.getOrDefault(user.getRole(), List.of()); }

    public Optional<AITool> find(User user, String name) {
        return toolsFor(user).stream().filter(t -> t.getName().equals(name)).findFirst();
    }
}
