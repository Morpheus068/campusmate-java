# 1. Encapsulation

## Concept
Bundling data (`private` fields) and the domain methods that validate or mutate that data inside a single class while hiding internal state from direct external modification.

## What Functionality It Performs in CampusMate

### 1. Entity Identity & Audit Timestamps (`BaseEntity.java`)
- **Live path:** `src/main/java/com/campusmate/model/BaseEntity.java`
- **Site feature:** Consistent unique IDs and `createdAt` / `updatedAt` tracking across all 21 JSON entities.
- **How it works:**
  - `id`, `createdAt`, and `updatedAt` are `private` fields.
  - Controlled getters/setters and `touch()` update `updatedAt` automatically on save, while template hooks (`writeFields` / `readFields`) manage safe JSON serialization.

### 2. Course Routine Clash & Capacity Protection (`Course.java`)
- **Live path:** `src/main/java/com/campusmate/model/Course.java`
- **Site feature:** Preventing time/room clashes and enforcing course seat capacity during Student Enrollment and Admin Class Routine management.
- **How it works:**
  - `slots`, `capacity`, `policy`, and `prerequisites` are `private`.
  - Domain behavior such as `conflictsWith(Course other)` encapsulates overlapping day/time checks so controllers and services never inspect raw slot lists directly to detect routine clashes.

### 3. Safe HTTP Request, Cookie & CSRF Wrapping (`HttpContext.java`)
- **Live path:** `src/main/java/com/campusmate/web/HttpContext.java`
- **Site feature:** Secure login cookies (`HttpOnly`, `SameSite=Lax`), CSRF header validation, and 2 MB request body limit across all 128 API endpoints.
- **How it works:**
  - Wraps the JDK's low-level `HttpExchange` streams, query parameters, cookies, and `MAX_BODY_BYTES = 2 MB` limit inside private fields.
  - Controllers use clean helper methods (`ctx.json()`, `ctx.cookie()`, `ctx.setCookie()`, `ctx.query()`) without touching raw socket streams.

### 4. Type-Safe JSON Data Access (`JsonObject.java`)
- **Live path:** `src/main/java/com/campusmate/json/JsonObject.java`
- **Site feature:** Safe parsing of all API payloads and `data/*.json` records without runtime type-cast crashes.
- **How it works:**
  - Hides the internal `LinkedHashMap<String, Object>` as `private`.
  - Exposes safe, default-aware getters (`getString`, `getInt`, `getDouble`, `getBoolean`, `getEnum`) for clean data extraction.
