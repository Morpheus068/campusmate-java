package com.campusmate.service;

import com.campusmate.exception.RateLimitException;
import com.campusmate.exception.UnauthorizedException;
import com.campusmate.exception.ValidationException;
import com.campusmate.model.Student;
import com.campusmate.model.User;
import java.util.UUID;
import com.campusmate.repository.Repositories;
import com.campusmate.security.PasswordHasher;
import com.campusmate.web.RateLimiter;
import java.time.Duration;
import java.time.LocalDateTime;

/** Login, password checking and password change. */
public class AuthService {
    private static final int MAX_FAILED_LOGINS = 5;
    private static final Duration LOCK_WINDOW = Duration.ofMinutes(5);

    private final Repositories repos;
    private final PasswordHasher hasher;
    private final AuditService audit;
    private final RateLimiter failedLogins = new RateLimiter();

    public AuthService(Repositories repos, PasswordHasher hasher, AuditService audit) {
        this.repos = repos;
        this.hasher = hasher;
        this.audit = audit;
    }

    public User login(String username, String password, String clientIp) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new ValidationException("Username and password are required");
        }
        String key = username.toLowerCase().trim() + "@" + clientIp;
        if (failedLogins.count(key, LOCK_WINDOW) >= MAX_FAILED_LOGINS) {
            throw new RateLimitException("Too many failed login attempts. Please wait a few minutes and try again.");
        }
        User user = repos.users.findByUsername(username.trim()).orElse(null);
        if (user == null || !hasher.matches(password, user.getPasswordHash())) {
            failedLogins.record(key);
            throw new UnauthorizedException("Invalid username or password");
        }
        if (!user.isActive()) throw new UnauthorizedException("This account is deactivated. Contact the administrator.");
        failedLogins.reset(key);
        user.setLastLoginAt(LocalDateTime.now().withNano(0));
        repos.users.save(user);
        audit.log(user, "LOGIN", "User", user.getId(), "Signed in");
        return user;
    }

    public void changePassword(User user, String current, String next) {
        if (!hasher.matches(current, user.getPasswordHash())) throw new ValidationException("Current password is incorrect");
        validateNewPassword(next);
        user.setPasswordHash(hasher.hash(next));
        repos.users.save(user);
        audit.log(user, "PASSWORD_CHANGED", "User", user.getId(), "Password changed");
    }

    public static void validateNewPassword(String next) {
        if (next == null || next.length() < 6) throw new ValidationException("New password must be at least 6 characters");
        if (next.length() > 100) throw new ValidationException("New password is too long");
    }

    public User loginOrRegisterGoogleUser(String email, String fullName) {
        if (email == null || email.isBlank()) throw new ValidationException("Google email is required");
        String normalized = email.trim().toLowerCase();
        User user = repos.users.findByEmail(normalized).orElse(null);
        if (user != null) {
            if (!user.isActive()) throw new UnauthorizedException("This account is deactivated. Contact the administrator.");
            user.setLastLoginAt(LocalDateTime.now().withNano(0));
            repos.users.save(user);
            audit.log(user, "LOGIN_GOOGLE", "User", user.getId(), "Signed in with Google");
            return user;
        }
        String base = normalized.substring(0, normalized.indexOf('@')).replaceAll("[^a-z0-9._-]", "");
        if (base.isBlank()) base = "student";
        String candidate = base;
        int suffix = 1;
        while (repos.users.findByUsername(candidate).isPresent()) {
            candidate = base + suffix++;
        }
        Student st = new Student();
        st.setId("stu-" + UUID.randomUUID().toString().substring(0, 8));
        st.setUsername(candidate);
        st.setEmail(normalized);
        st.setFullName(fullName == null || fullName.isBlank() ? candidate : fullName.trim());
        st.setPasswordHash(hasher.hash(UUID.randomUUID().toString()));
        st.setActive(true);
        st.setStudentId(base.toUpperCase());
        st.setLastLoginAt(LocalDateTime.now().withNano(0));
        repos.users.save(st);
        audit.log(st, "REGISTER_GOOGLE", "User", st.getId(), "Created student account via Google OAuth");
        return st;
    }

    public String hash(String raw) { return hasher.hash(raw); }
}
