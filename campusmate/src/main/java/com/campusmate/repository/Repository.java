package com.campusmate.repository;

import com.campusmate.model.BaseEntity;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Generic repository interface (abstraction + generics).
 *
 * The services only talk to this interface, never to files directly. If the
 * storage changed tomorrow (e.g. to a SQL database) only the implementation
 * would change - this is the Dependency Inversion idea.
 *
 * @param <T> any stored entity type
 */
public interface Repository<T extends BaseEntity> {

    List<T> findAll();

    Optional<T> findById(String id);

    List<T> findWhere(Predicate<T> condition);

    /** Default methods in interfaces can contain shared behaviour. */
    default Optional<T> findFirst(Predicate<T> condition) {
        return findWhere(condition).stream().findFirst();
    }

    default long countWhere(Predicate<T> condition) {
        return findWhere(condition).size();
    }

    T save(T entity);

    List<T> saveAll(List<T> entities);

    boolean deleteById(String id);

    int deleteWhere(Predicate<T> condition);

    long count();
}
