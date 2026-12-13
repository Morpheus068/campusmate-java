package com.campusmate.security;

/** Abstraction for password hashing - the rest of the app does not care which algorithm is used. */
public interface PasswordHasher {
    String hash(String rawPassword);

    boolean matches(String rawPassword, String storedHash);
}
