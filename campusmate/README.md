# CampusMate

**Your Campus, Your Academics, One Platform.**

CampusMate is a University Academic Management System for students, teachers and administrators, built as an **OOP lab project in pure Java 17**.
There is no framework and no external library: the web server, JSON parser, file database, security and AI client all use only the JDK.
That keeps every Java concept (classes, inheritance, polymorphism, interfaces, generics, exceptions, threads, file I/O) visible and easy to explain. See **[docs/OOP-CONCEPTS.md](docs/OOP-CONCEPTS.md)** for a viva guide.

* Backend: Java 17, `com.sun.net.httpserver` REST API, layered architecture (controller → service → repository → storage)
* Frontend: HTML5, CSS3, vanilla JavaScript (ES modules + Fetch API), responsive down to mobile
* Storage: JSON text files in `data/`, with locking, atomic writes, automatic backups and corruption recovery
* AI: **CampusMate AI**, an assistant that can *act* (create study plans and reminders, schedule exams, post announcements, review approvals) through any OpenAI-compatible API or Anthropic
* Auto-pilot: rule-based automation that creates exam/assignment reminders and attendance warnings even without an AI key

---

## 1. Run it

You need **JDK 17 or newer** (`java -version`). Maven is optional.

| How | Command |
|---|---|
| Windows, no Maven | double-click **`run.bat`** |
| macOS / Linux, no Maven | `./run.sh` |
| Maven | `mvn compile exec:java` |
| Runnable JAR | `mvn package` then `java -jar target/campusmate.jar` |
| IntelliJ / Eclipse / VS Code | open the folder as a Maven project and run `com.campusmate.CampusMateApp` (working directory = project folder) |

Then open **http://localhost:8080**.

### Demo accounts

| Role | Username | Password |
|---|---|---|
| Student | `student` | `student123` |
| Teacher | `teacher` | `teacher123` |
| Admin | `admin` | `admin123` |

More: students `ayesha`, `rafi`, `mitu`, `sakib`, `priya`, `imran`, `nabila` (password `student123`); teachers `sultana`, `karim`, `ahmed` (password `teacher123`).

On the **first start** the app creates `data/` and fills it with a realistic demo semester (dates relative to today). It never overwrites existing data. To start over, stop the server and delete the `data/` folder. To start with an empty system (admin only): `run.bat --no-demo-data`.

### Self-test

`test.bat` / `./test.sh` runs 27 checks without any test framework: JSON parsing, grading, CSV, password hashing, **40 simultaneous writes to the same file**, recovery from a corrupted file and path-traversal protection.

---

## 2. Set up CampusMate AI

1. Copy `.env.example` to `.env` in the project folder.
2. Pick a provider and paste your key. Free and easy for students: **Google Gemini**. Get a key at <https://aistudio.google.com/apikey>:
   ```
   AI_PROVIDER=gemini
   AI_API_KEY=your-key-here
   ```
   Other options: `openai`, `groq` (free tier), `openrouter`, `anthropic`, `ollama` (local, no key), or `custom` with `AI_API_URL`.
   `AI_MODEL` overrides the preset model. Model names change over time, so check your provider's docs if you get a "model not found" error.
3. Restart the server. The console prints `AI : Google Gemini / ...` when it is configured.

The key stays on the server. The browser never sees it, and every AI request goes through `POST /api/ai/chat`.
If no key is set, the AI page shows a clear setup message. It never fakes answers.

### What the AI can do

The AI gets a list of **tools** for the signed-in user's role. Java runs each tool with that user's permissions, so the AI can never see another student's private data.

| Role | Reads | Actions |
|---|---|---|
| Student | profile, courses, routine, exams, assignments, attendance, results, reminders, announcements, course catalogue with eligibility | create a reminder, **save a whole study plan as reminders**, tick reminders, update assignment progress, request enrollment (after confirming), CGPA what-if, run auto-pilot |
| Teacher | courses, student lists, attendance reports, low-attendance list, performance, exams and assignments | post course announcements, create assignments, schedule exams, create reminders |
| Admin | system overview, pending enrollments, marks queue, student search, low attendance | approve or reject enrollments, post announcements, run auto-pilot for everyone |

Every action appears in the chat as a purple chip (for example "Saved study plan (5 sessions)"), is written to the audit log, and counts towards the per-user limits (Settings: messages per day and per minute). Token usage is stored in `data/ai-usage.json`.

Try: *"Plan my study schedule for this week around my exams and save it as reminders"*, or in Banglish: *"amar attendance kemon? kon course e risk ache?"*

### Auto-pilot (no AI key needed)

`automation/` contains four rules that run every hour, when a student signs in, and on demand:
exam reminders (evening before), assignment reminders (12 h before the deadline), weekly low-attendance warnings, and overdue-assignment alerts. They never create the same item twice.

---

## 3. Features

**Student**: dashboard with today's class timeline, course catalogue with live eligibility check, enrollment requests and drop, enrollment history, weekly routine, attendance per course with history and "classes needed to recover", exams, assignments (progress tracking and link/text submission), published marks, transcript with GPA per semester and CGPA, CGPA planner with target CGPA and saved plans, announcements, notifications, reminders, anonymous teacher feedback, CampusMate AI.

**Teacher**: dashboard, course and student lists, take and edit attendance, assignments with submissions, exams, marks entry (draft → submit), student performance with at-risk flags, course announcements, routine, AI.

**Admin**: dashboard, students and teachers (create, edit, deactivate, reset password, delete), departments, programs, semesters (enrollment window, current semester), courses with weekly routine and prerequisites, routine with room-clash check, enrollment approvals and manual enrollment, exams, assignments, marks approval and publishing, final result publication (UGC grading), announcements targeted by university/department/program/semester/batch/section/course, auto-pilot, CSV export, validated CSV import (all-or-nothing), manual backup, roles and permissions, audit log, teacher feedback, settings.

### Academic rules enforced on the server

* Maximum 21 credits per semester (configurable)
* No duplicate enrollment, no retaking a passed course
* Course capacity, enrollment window (add/drop dates), `OPEN` / `APPROVAL_REQUIRED` / `CLOSED` policies
* Prerequisites (must have passed the course)
* Routine clashes between a student's courses
* Minimum attendance 75% (configurable); late = present, excused not counted
* Marks workflow `DRAFT → SUBMITTED → APPROVED → PUBLISHED`; students only see published marks; submitted marks are locked
* Final results use the **UGC Bangladesh uniform grading** scale (A+ = 80%+ = 4.00 … F < 40%)

---

## 4. Project structure

```
campusmate/
├── pom.xml                 Maven build (no dependencies)
├── run.bat / run.sh        compile + run without Maven
├── test.bat / test.sh      self-test
├── .env.example            configuration template (copy to .env)
├── docs/
│   ├── OOP-CONCEPTS.md     where each OOP concept is used (viva guide)
│   └── API.md              all 126 REST endpoints + example bodies
├── postman/                Postman collection
├── sample-data/            what data/ looks like after the first start (reference only)
└── src/main/
    ├── java/com/campusmate/
    │   ├── CampusMateApp.java   entry point
    │   ├── AppContext.java      creates and wires all objects
    │   ├── config/              .env / environment reader
    │   ├── web/                 HTTP server, router, sessions, CSRF, static files
    │   ├── controller/          REST endpoints per role
    │   ├── service/             business rules (+ grading/)
    │   ├── repository/          Repository<T> interface and JSON implementation
    │   ├── storage/             file locks, atomic writes, backups, demo data
    │   ├── model/               entities (+ enums/)
    │   ├── ai/                  CampusMate AI agent, providers/, tools/
    │   ├── automation/          auto-pilot rules
    │   ├── security/            password hashing
    │   ├── json/                JSON parser/writer
    │   ├── exception/           exception hierarchy
    │   ├── util/                validation, CSV
    │   └── selftest/            framework-free tests
    └── resources/static/
        ├── index.html           sign-in page
        ├── app.html             app shell (sidebar, top bar)
        ├── css/style.css
        └── js/                  api.js, app.js (router), auth.js, components.js, views/*.js
```

At runtime the app creates `data/` (21 JSON files) and `backups/` next to `pom.xml`.

---

## 5. Security

* Passwords hashed with salted **PBKDF2-HMAC-SHA256** (120 000 iterations, JDK built-in, comparable to BCrypt)
* Server-side sessions in an `HttpOnly`, `SameSite=Strict` cookie; new session on every login (prevents fixation); 2-hour idle timeout
* **CSRF token** required on every POST/PUT/DELETE (`X-CSRF-Token` header)
* Role check on every endpoint plus ownership checks in services (a teacher can only touch their own courses)
* Login throttling: 5 failed attempts per username+IP → 5-minute lock
* Validation with complete error lists; central error handler (no stack traces or file paths in responses)
* Safe file names only (no `../` path traversal); static files served from the classpath only
* Security headers (Content-Security-Policy, X-Frame-Options, nosniff); all user text escaped in the UI; CSV export protected against formula injection
* AI key only in `.env` / environment variables; `.env` is git-ignored

---

## 6. Limitations (honest notes)

* **JSON files are not a database server.** Locking works inside one running app, which is perfect for a local lab demo. Do not run two copies on the same `data/` folder, and do not expect database-level performance with thousands of users.
* Sessions and rate-limit counters are in memory on purpose; after a restart everyone signs in again. All academic data is on disk.
* Assignment submissions are links or text (no file upload), which avoids storing untrusted files on the server.
* Roles are fixed (Student, Teacher, Admin) with built-in permission lists shown on the Roles page; custom roles are not editable.
* The built-in HTTP server has no HTTPS. For anything beyond a local demo, put it behind a reverse proxy with TLS.
* Fonts (Inter, Poppins) load from Google Fonts; offline, the system font is used instead.

---

## 7. Troubleshooting

| Problem | Fix |
|---|---|
| `javac` not found | Install JDK 17+ (not only a JRE) and add it to PATH. |
| Port 8080 in use | Set `PORT=8081` in `.env`. |
| AI says "rejected the API key" | Check `AI_API_KEY` and `AI_PROVIDER` in `.env`, then restart. |
| AI says "model not found" | Set `AI_MODEL` to a model your provider currently offers. |
| "Security token missing or expired" | Reload the page (the server restarted). |
| Want fresh demo data | Stop the server, delete `data/`, start again. |

## 8. What changed from the previous Java version

The earlier `campusmate-java-clean` project had 3 Java classes, sample data held in memory (lost on restart), no login, no roles and server-rendered Thymeleaf pages. This version is a full rewrite with:
persistent JSON storage, authentication and role-based authorization, 126 REST endpoints, complete student/teacher/admin panels, academic rules, the marks approval workflow, results/CGPA, CampusMate AI with real actions, auto-pilot automation, and a new responsive interface.
The original Next.js/Prisma project (`campusmate-updates-v4.zip`) was not available when this version was built, so its schema was not compared field by field.
