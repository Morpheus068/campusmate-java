# 3. Abstraction

## Concept
Hiding complex low-level implementation details (file locking, cryptographic hashing, HTTP AI calls, and grading math) behind clean interfaces (`interface`) and `abstract` classes so callers only interact with simple, stable method contracts.

## What Functionality It Performs in CampusMate

### 1. Thread-Safe Data Persistence (`Repository.java` & `JsonRepository.java`)
- **Live paths:**
  - `src/main/java/com/campusmate/repository/Repository.java`
  - `src/main/java/com/campusmate/repository/JsonRepository.java`
- **Site feature:** Reliable saving and loading of all 21 entities (Users, Courses, Enrollments, Attendance, Marks, Announcements, etc.) without data corruption.
- **How it works:**
  - `Repository<T extends BaseEntity>` defines clean CRUD contracts: `findAll()`, `findById(id)`, `findWhere(condition)`, `save(entity)`, `saveAll(entities)`, and `deleteById(id)`.
  - `JsonRepository<T>` hides per-file thread locking, atomic temp-file writes, and rotating backups in `data/*.json`.
  - Services only call `repository.save(...)` or `repository.findWhere(...)` without knowing anything about file locks or JSON serialization.

### 2. Bangladesh UGC Grading Contract (`GradingScheme.java` & `UgcGradingScheme.java`)
- **Live paths:**
  - `src/main/java/com/campusmate/service/grading/GradingScheme.java`
  - `src/main/java/com/campusmate/service/grading/UgcGradingScheme.java`
- **Site feature:** Student CGPA Planner (`/student/cgpa`), Semester Results, and Teacher Marks Grading.
- **How it works:**
  - `GradingScheme` exposes only `name()`, `gradeFor(double percentage)`, `gradeForLetter(String letter)`, and `scale()`.
  - `UgcGradingScheme` implements the official Bangladesh UGC 4.00 grading scale (`80%+ = A+ / 4.00` down to `<40% = F / 0.00`).
  - Controllers and CGPA calculators depend on the `GradingScheme` interface, so supporting a different university grading scale only requires adding a new implementation class.

### 3. Multi-Vendor AI Integration (`AIProvider.java` & `AbstractHttpAIProvider.java`)
- **Live paths:**
  - `src/main/java/com/campusmate/ai/provider/AIProvider.java`
  - `src/main/java/com/campusmate/ai/provider/AbstractHttpAIProvider.java`
  - `src/main/java/com/campusmate/ai/provider/OpenAICompatibleProvider.java`
  - `src/main/java/com/campusmate/ai/provider/AnthropicProvider.java`
- **Site feature:** CampusMate AI Assistant (study plans, reminders, exam scheduling, announcements, and approval reviews).
- **How it works:**
  - `AIProvider` exposes one unified contract: `complete(String systemPrompt, List<AIMessage> messages, List<AITool> tools)`.
  - `AbstractHttpAIProvider` handles shared JDK `HttpClient` timeouts and JSON requests, while `OpenAICompatibleProvider` (Gemini, OpenAI, Groq, OpenRouter, Ollama) and `AnthropicProvider` hide vendor-specific payload formats.

### 4. Password Security (`PasswordHasher.java` & `Pbkdf2PasswordHasher.java`)
- **Live paths:**
  - `src/main/java/com/campusmate/security/PasswordHasher.java`
  - `src/main/java/com/campusmate/security/Pbkdf2PasswordHasher.java`
- **Site feature:** User Login, Account Registration, and Password Hashing (`/api/auth/login`).
- **How it works:**
  - `PasswordHasher` exposes only `hash(String rawPassword)` and `matches(String rawPassword, String storedHash)`.
  - `Pbkdf2PasswordHasher` hides random salt generation and 120,000-iteration PBKDF2-HMAC-SHA256 hashing behind those two methods.
