# 3. Abstraction

Abstraction exposes clean contracts (interfaces and abstract classes) while hiding complex implementation details.

- **`Repository.java` & `JsonRepository.java`**: Abstracts CRUD operations (`findAll`, `findById`, `findWhere`, `save`, `saveAll`, `delete`) over thread-safe, locked, atomic JSON file storage (`data/*.json`).
- **`GradingScheme.java` & `UgcGradingScheme.java`**: Abstracts the Bangladesh UGC uniform grading scale (80%+ = A+ = 4.00 down to <40% = F) from controllers and CGPA calculators.
- **`AIProvider.java`**: Abstracts Gemini, OpenAI-compatible, Anthropic, and Ollama behind a single `chat(...)` contract.
- **`PasswordHasher.java`**: Abstracts salted PBKDF2-HMAC-SHA256 (120,000 iterations) password hashing and verification.
