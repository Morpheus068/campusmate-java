# 4. Polymorphism

## Concept
Allowing a single parent class or interface reference to execute different behaviors at runtime depending on the actual subclass object (**runtime polymorphism / method overriding**), or defining multiple methods with the same name and different parameters (**compile-time polymorphism / method overloading**).

## What Functionality It Performs in CampusMate

### 1. Dynamic REST Route Registration (`Controller.java` -> Role Controllers)
- **Live paths:**
  - `src/main/java/com/campusmate/controller/Controller.java`
  - `src/main/java/com/campusmate/controller/AuthController.java`
  - `src/main/java/com/campusmate/controller/StudentController.java`
  - `src/main/java/com/campusmate/controller/TeacherController.java`
  - `src/main/java/com/campusmate/controller/AdminController.java`
  - `src/main/java/com/campusmate/controller/AIController.java`
  - `src/main/java/com/campusmate/controller/CommonController.java`
- **Site feature:** All 128 REST API endpoints powering Student, Teacher, Admin, AI, and Google OAuth (`@diu.edu.bd`) portals.
- **How it works:**
  - `Controller` is an `abstract` parent class declaring `public abstract void register(Router router)`.
  - At startup, `CampusMateApp` loops through a `List<Controller>` and calls `c.register(router)` on every controller.
  - At runtime, Java automatically invokes each subclass's overridden `register(...)` method—`AuthController` mounts login and `/api/auth/google` OAuth routes, `StudentController` mounts routine/enrollment/CGPA routes, and `AdminController` mounts department/marks-publication routes.

### 2. Role-Based User Deserialization (`UserRepository.java` -> `Student`, `Teacher`, `Admin`)
- **Live paths:**
  - `src/main/java/com/campusmate/repository/UserRepository.java`
  - `src/main/java/com/campusmate/model/User.java`
  - `src/main/java/com/campusmate/model/Student.java`
  - `src/main/java/com/campusmate/model/Teacher.java`
  - `src/main/java/com/campusmate/model/Admin.java`
- **Site feature:** Unified authentication and role-specific dashboards from a single `users.json` file.
- **How it works:**
  - `UserRepository` extends `JsonRepository<User>`. When loading `users.json`, it inspects the `"role"` field and dynamically creates `new Admin()`, `new Teacher()`, or `new Student()`.
  - Callers work with a generic `User` reference and call `user.getRole()` or `user.toApiJson()`; Java's runtime polymorphism executes the exact subclass's fields (`studentId`/`section` vs `employeeId`/`office` vs `adminCode`).

### 3. Auto-Pilot Rule Dispatch (`AutomationRule.java` -> 4 Rule Subclasses)
- **Live paths:**
  - `src/main/java/com/campusmate/automation/AutomationRule.java`
  - `src/main/java/com/campusmate/automation/AutomationEngine.java`
  - `src/main/java/com/campusmate/automation/ExamReminderRule.java`
  - `src/main/java/com/campusmate/automation/AssignmentDeadlineRule.java`
  - `src/main/java/com/campusmate/automation/LowAttendanceRule.java`
  - `src/main/java/com/campusmate/automation/OverdueAssignmentRule.java`
- **Site feature:** Automated Student Reminders & Low-Attendance Warnings (runs hourly via `ScheduledExecutorService` and on student login).
- **How it works:**
  - `AutomationEngine` maintains a `List<AutomationRule>` and loops over students calling `rule.applyTo(student)` on each rule.
  - Each subclass executes its own behavior polymorphically—sending evening-before exam reminders, 12-hour assignment deadline alerts, weekly `<75%` attendance warnings, or overdue assignment notices—without any `if-else` type checks in `AutomationEngine`.
