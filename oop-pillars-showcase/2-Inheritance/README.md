# 2. Inheritance

## Concept
Defining shared attributes and behavior in a parent (super) class and specializing them in child (sub) classes using `extends`, avoiding code duplication and modeling real **"is-a"** relationships.

## What Functionality It Performs in CampusMate

### 1. University User Role Hierarchy (`User -> Student, Teacher, Admin`)
- **Live paths:**
  - `src/main/java/com/campusmate/model/User.java`
  - `src/main/java/com/campusmate/model/Student.java`
  - `src/main/java/com/campusmate/model/Teacher.java`
  - `src/main/java/com/campusmate/model/Admin.java`
- **Site feature:** Unified authentication (password login & `@diu.edu.bd` Google OAuth) + role-specific Student, Teacher, and Admin portals.
- **How it works:**
  - `User` (`abstract` parent extending `BaseEntity`) holds shared fields (`username`, `passwordHash`, `fullName`, `email`, `active`, `lastLoginAt`) and declares `abstract Role getRole()`.
  - `Student extends User` adds `studentId`, `departmentId`, `programId`, `batch`, `section`, and `semesterNumber` (used for DIU routine filtering and CGPA tracking).
  - `Teacher extends User` adds `employeeId`, `designation`, `departmentId`, and `office` (used for attendance, assignments, and marks entry).
  - `Admin extends User` adds `adminCode` and full administrative management permissions.

### 2. Custom Domain Exception Hierarchy (`AppException -> Specific API Exceptions`)
- **Live path:** `src/main/java/com/campusmate/exception/AppException.java`
- **Site feature:** Clean, consistent HTTP error responses (`400`, `401`, `403`, `404`, `409`) across all 128 API endpoints without leaking Java stack traces.
- **How it works:**
  - `AppException` extends `RuntimeException` and stores an HTTP status code alongside the error message.
  - Specialized subclasses (`ValidationException`, `UnauthorizedException`, `ForbiddenException`, `NotFoundException`, and `ConflictException`) inherit from `AppException` so `ApiServer` maps every thrown exception to the exact JSON error response.
