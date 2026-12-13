package com.campusmate.repository;

import com.campusmate.json.JsonObject;
import com.campusmate.model.BaseEntity;

/**
 * Functional interface that creates an empty entity for a raw JSON record.
 * Usually just a constructor reference like {@code Course::new} wrapped in a lambda,
 * but UserRepository uses it to choose Student / Teacher / Admin (polymorphism).
 */
@FunctionalInterface
public interface EntityFactory<T extends BaseEntity> {
    T create(JsonObject raw);
}
