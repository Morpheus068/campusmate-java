# 2. Inheritance

Inheritance lets subclasses share common fields and behavior from a parent class while specializing role-specific data.

- **`User.java` (abstract parent)**: Holds shared authentication and profile fields (`username`, `passwordHash`, `fullName`, `email`, `active`, `lastLoginAt`) and declares `abstract Role getRole()`.
- **`Student.java` extends `User`**: Adds `studentId`, `departmentId`, `programId`, `batch`, `section`, and `semesterNumber` (used for `@diu.edu.bd` Google OAuth auto-registration and student routine/CGPA views).
- **`Teacher.java` extends `User`**: Adds `employeeId`, `designation`, `departmentId`, and `office` (used for attendance, assignments, and marks entry).
- **`Admin.java` extends `User`**: Adds `adminCode` and full administrative permissions.
- **`AppException.java`**: Base runtime exception extended by `ValidationException`, `UnauthorizedException`, `ForbiddenException`, `NotFoundException`, and `ConflictException` for centralized API error mapping.
