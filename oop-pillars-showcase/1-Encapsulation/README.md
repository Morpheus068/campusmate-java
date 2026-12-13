# 1. Encapsulation

Encapsulation binds data (`private` fields) with the methods that validate and protect it.

- **`BaseEntity.java`**: Keeps `id`, `createdAt`, and `updatedAt` private with controlled getters/setters and template JSON serialization hooks (`writeFields` / `readFields`).
- **`Course.java`**: Keeps course `slots`, `capacity`, `policy`, and `prerequisites` private, exposing domain behavior like `conflictsWith(Course other)` to prevent routine clashes.
- **`HttpContext.java`**: Wraps the JDK's raw `HttpExchange` streams, query parameters, cookies, and size limits (`MAX_BODY_BYTES = 2 MB`) behind clean helper methods (`ctx.json()`, `ctx.cookie()`, `ctx.setCookie()`).
- **`JsonObject.java`**: Hides the internal `LinkedHashMap<String, Object>` and exposes type-safe getters (`getString`, `getInt`, `getDouble`, `getBoolean`, `getEnum`).
