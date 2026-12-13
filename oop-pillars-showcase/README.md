# CampusMate — Java 17 4 Pillars of OOP Showcase

This folder organizes the live **Java 17 (pure JDK, zero-framework)** backend code by the **four pillars of Object-Oriented Programming** so you can demonstrate each concept and the exact website feature it powers during your OOP lab presentation.

> **Note:** These `.java` files are exact copies of the active production classes in `src/main/java/com/campusmate/`. Each subfolder's `README.md` maps every class and method to the exact live website workflow.

## Quick Presentation Guide

| Folder | OOP Pillar | Website Functionality Powered | Key Files to Open |
| --- | --- | --- | --- |
| `1-Encapsulation/` | **Encapsulation** | Private entity IDs/timestamps, course capacity & routine conflict checks (`conflictsWith`), safe request/cookie/CSRF wrapping (`HttpContext`), and hiding password hashes (`User.toApiJson()`) | `BaseEntity.java`, `Course.java`, `HttpContext.java`, `JsonObject.java` |
| `2-Inheritance/` | **Inheritance** | Shared institutional user model (`User -> Student, Teacher, Admin`) supporting both `@diu.edu.bd` Google OAuth and role-based dashboards, plus centralized custom exception hierarchy | `User.java`, `Student.java`, `Teacher.java`, `Admin.java`, `AppException.java` |
| `3-Abstraction/` | **Abstraction** | Hiding JSON file persistence behind `Repository<T>`, Bangladesh UGC 4.0 grading behind `GradingScheme`, AI vendors behind `AIProvider`, and PBKDF2 hashing behind `PasswordHasher` | `Repository.java`, `JsonRepository.java`, `GradingScheme.java`, `UgcGradingScheme.java`, `AIProvider.java`, `PasswordHasher.java` |
| `4-Polymorphism/` | **Polymorphism** | Polymorphic route registration across role controllers (`Controller.register`), `UserRepository` deserializing `Student/Teacher/Admin` from `users.json`, and `AutomationEngine` running `AutomationRule` tasks | `Controller.java`, `AuthController.java`, `StudentController.java`, `UserRepository.java`, `AutomationRule.java` |
