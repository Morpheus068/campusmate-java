# OOP concepts in CampusMate (viva guide)

CampusMate uses no framework, so every OOP idea is visible in plain Java.
For each concept: what it means, where to find it, and a one-line explanation you can give in a viva.

> Paths are relative to `src/main/java/com/campusmate/`.

## 1. Class and object

| Where | What to say |
|---|---|
| `model/Course.java`, `model/Student.java`, ... | Each class is a blueprint; `new Course()` creates an object with its own state. |
| `AppContext.java` | Creates exactly one object of every service and wires them together. |

## 2. Encapsulation

Fields are `private` and only reachable through getters/setters or methods that protect the rules.

| Where | What to say |
|---|---|
| `model/BaseEntity.java` | `id`, `createdAt`, `updatedAt` are private; `touch()` is the only way to change `updatedAt`. |
| `json/JsonObject.java` | The internal `Map` is hidden; callers use typed getters such as `getInt()` or `getDate()`. |
| `web/HttpContext.java` | Hides the raw `HttpExchange` streams; controllers just call `ctx.json()` or `ctx.param("id")`. |
| `model/User.java` → `toApiJson()` | The password hash never leaves the object through the API. |

## 3. Inheritance

| Parent | Children | What to say |
|---|---|---|
| `model/BaseEntity` (abstract) | 20 entity classes + `User` | All records share id + timestamps + JSON conversion. |
| `model/User` (abstract) | `Student`, `Teacher`, `Admin` | Shared login fields live once in `User`. |
| `exception/AppException` | `NotFoundException`, `ValidationException`, `ForbiddenException`, ... | Every error carries its HTTP status. |
| `ai/provider/AbstractHttpAIProvider` | `OpenAICompatibleProvider`, `AnthropicProvider` | Shared HTTP + error handling, each child speaks one API format. |
| `automation/AbstractAutomationRule` | 4 rule classes | Shared fields (id, name, description). |
| `controller/Controller` | 6 controllers | Shared helpers `ok()` and `created()`. |
| `repository/JsonRepository<User>` | `UserRepository` | Adds `findByUsername()`, `findStudents()`. |

## 4. Polymorphism

**Runtime (overriding)**

| Where | What to say |
|---|---|
| `User.getRole()`, `getCode()`, `getDisplayTitle()` | Same call, different answer for Student / Teacher / Admin. |
| `UserRepository` constructor | Reads the `"role"` field and creates a `Student`, `Teacher` or `Admin`: one list `List<User>` holds all three. |
| `CampusMateApp.main` → `for (Controller c : controllers) c.register(router)` | Each controller registers its own routes. |
| `AutomationEngine.runFor()` → `rule.applyTo(student)` | Loops over `List<AutomationRule>`; each rule does something different. |
| `AIService` → `provider.complete(...)` | Works the same whether the provider is OpenAI, Gemini, Groq or Anthropic. |
| `GpaCalculator.gpa(Collection<? extends CreditBearing>)` | Accepts real `CourseResult`s and hypothetical `PlannedCourse`s. |

**Compile time (overloading)**

| Where | What to say |
|---|---|
| `Json.stringify(Object)` / `stringify(Object, boolean pretty)` | Same name, different parameters. |
| `JsonObject.getString(key)` / `getString(key, default)` | |
| `ApiResponse.ok(data)` / `ok(message, data)` | |
| `ValidationException(List)` / `ValidationException(String)` | Overloaded constructors. |

## 5. Abstraction (abstract classes and interfaces)

| Interface / abstract class | Implementations | What to say |
|---|---|---|
| `repository/Repository<T>` | `JsonRepository<T>` | Services depend on the interface, not on files. Swapping to SQL would only need a new class. |
| `ai/provider/AIProvider` | `OpenAICompatibleProvider`, `AnthropicProvider` | Provider adapter: not tied to one AI company. |
| `service/grading/GradingScheme` | `UgcGradingScheme` | Another university's scale = one new class. |
| `service/grading/CreditBearing` | `CourseResult`, `PlannedCourse` | Anything with credits + grade point can join a GPA calculation. |
| `security/PasswordHasher` | `Pbkdf2PasswordHasher` | |
| `automation/AutomationRule` | 4 rules | |
| `ai/tools/Toolkit` | `StudentToolkit`, `TeacherToolkit`, `AdminToolkit` | |
| `json/JsonSerializable` | entities, `JsonObject`, `ClassSlot` | The JSON writer treats them all the same way. |

## 6. Generics

| Where | What to say |
|---|---|
| `Repository<T extends BaseEntity>` and `JsonRepository<T>` | One repository class serves all 21 data files, type-safe. |
| `EntityFactory<T>` | Creates the right type when reading JSON. |
| `JsonObject.getEnum(String, Class<E>, E)` | Generic method with a bounded type `E extends Enum<E>`. |
| `Collection<? extends CreditBearing>` in `GpaCalculator` | Wildcard: accepts lists of any subtype. |

## 7. Interfaces with lambdas (functional interfaces)

| Where | What to say |
|---|---|
| `web/RouteHandler` | Each endpoint is a lambda: `ctx -> service.list()`. |
| `ai/tools/ToolFunction` + `FunctionTool` | AI tools are written as lambdas. |
| `repository/EntityFactory` | `r -> new Course()` |
| `Repository.findWhere(Predicate<T>)` | Searching with conditions: `e -> e.isActive()`. |

## 8. Enums with fields and methods

`model/enums/Role.java` has a constructor, fields (`label`, `permissions`) and a method `can(permission)`.
Other enums (`EnrollmentStatus`, `MarkStatus`, `ExamType`, ...) model fixed sets of states.

## 9. Exception handling

* Custom hierarchy in `exception/` (unchecked) and `ai/AIProviderException` (checked).
* Central handler: `web/ApiServer.handle()` catches everything and turns it into a JSON error with the right status code, so no stack traces reach the browser.
* `try-with-resources` in `StaticFileHandler`, `HttpContext.body()`, `JsonFileStorage.listBackups()`.
* `finally` blocks always release file locks in `JsonFileStorage`.

## 10. Collections

`ArrayList`, `LinkedHashMap` (keeps JSON key order), `HashMap`, `HashSet`, `EnumMap` (`ToolRegistry`), `TreeMap` (semesters sorted by date in `ResultService`), `ArrayDeque` (sliding window in `RateLimiter`), `ConcurrentHashMap` (sessions, locks). Streams are used for filtering and grouping.

## 11. Multithreading and synchronisation

| Where | What to say |
|---|---|
| `web/WebServer` | A fixed thread pool (16 threads) serves requests in parallel. |
| `storage/FileLockManager` + `JsonFileStorage.withWriteLock()` | `ReentrantReadWriteLock` per file: many readers, one writer, so simultaneous requests never lose data. The self-test proves it with 40 parallel writes. |
| `automation/AutomationEngine` | `ScheduledExecutorService` runs the rules every hour in a daemon thread. |
| `web/RateLimiter` | `synchronized` blocks on each queue. |

## 12. File I/O

`storage/JsonFileStorage`: reads/writes with `java.nio.file.Files`, writes to a temp file then `ATOMIC_MOVE`s it (no half-written files), keeps rotating backups, and moves corrupted files aside before restoring the newest valid backup.

## 13. Design patterns you can name

| Pattern | Where |
|---|---|
| Template Method | `BaseEntity.toJson()` / `loadFrom()` call the abstract `writeFields()` / `readFields()`; `User` does it again with `writeProfile()`. |
| Strategy | `GradingScheme`, `PasswordHasher` |
| Adapter | `AIProvider` implementations convert our `AIMessage` to each vendor's format. |
| Factory | `AIProviderFactory`, `EntityFactory`, static factories `AIMessage.user()` / `ApiResponse.ok()` |
| Repository | `repository/` |
| Builder | `ai/tools/Schema.Obj` (`object(...).required(...).build()`) |
| Registry | `ToolRegistry`, `Repositories` |
| Composition root / dependency injection | `AppContext` |
| Front controller | `ApiServer` (one entry point for every `/api` request) |

## 14. Layered architecture

```
Browser (HTML + CSS + JS, fetch)
   │  JSON over HTTP
   ▼
web/ApiServer + Router  ── checks session, role, CSRF
   ▼
controller/*            ── reads request, calls services
   ▼
service/*               ── business rules (credit limit, clashes, approval workflow, ...)
   ▼
repository/*            ── Repository<T> interface
   ▼
storage/JsonFileStorage ── locks, atomic writes, backups
   ▼
data/*.json
```

Each layer only talks to the one below it.
