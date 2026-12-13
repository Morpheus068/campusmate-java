package com.campusmate.repository;

import com.campusmate.model.Admin;
import com.campusmate.model.Student;
import com.campusmate.model.Teacher;
import com.campusmate.model.User;
import com.campusmate.storage.JsonFileStorage;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Stores all users in users.json. The "role" field decides which subclass is
 * created when a record is read back (polymorphic deserialization).
 */
public class UserRepository extends JsonRepository<User> {

    public UserRepository(JsonFileStorage storage) {
        super(storage, "users.json", raw -> {
            String role = raw.getString("role", "STUDENT");
            switch (role) {
                case "ADMIN": return new Admin();
                case "TEACHER": return new Teacher();
                default: return new Student();
            }
        });
    }

    public Optional<User> findByUsername(String username) {
        if (username == null) return Optional.empty();
        return findFirst(u -> username.equalsIgnoreCase(u.getUsername()));
    }

    public Optional<User> findByEmail(String email) {
        if (email == null) return Optional.empty();
        return findFirst(u -> email.equalsIgnoreCase(u.getEmail()));
    }

    public List<Student> findStudents() {
        return findAll().stream().filter(u -> u instanceof Student).map(u -> (Student) u).collect(Collectors.toList());
    }

    public List<Teacher> findTeachers() {
        return findAll().stream().filter(u -> u instanceof Teacher).map(u -> (Teacher) u).collect(Collectors.toList());
    }

    public Optional<Student> findStudent(String id) {
        return findById(id).filter(u -> u instanceof Student).map(u -> (Student) u);
    }

    public Optional<Teacher> findTeacher(String id) {
        return findById(id).filter(u -> u instanceof Teacher).map(u -> (Teacher) u);
    }

    public String nameOf(String userId) {
        return findById(userId).map(User::getFullName).orElse("Unknown");
    }
}
