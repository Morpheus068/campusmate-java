# 4. Polymorphism

Polymorphism allows a single interface or parent reference to execute different behaviors depending on the runtime object.

- **`Controller.java` (`AuthController`, `StudentController`, etc.)**: `CampusMateApp` loops over `List<Controller>` and calls `c.register(router)`—each controller registers its own role-specific REST routes and Google OAuth endpoints (`/api/auth/google`, `/api/auth/google/callback`).
- **`UserRepository.java`**: Stores and returns `List<User>` containing `Student`, `Teacher`, and `Admin` objects, dynamically instantiating the right subclass from the `"role"` field in `users.json`.
- **`AutomationRule.java`**: `AutomationEngine` runs a `List<AutomationRule>` hourly and on student login, dispatching exam reminders, assignment reminders, and low-attendance alerts polymorphically.
