# CampusMate REST API

All endpoints live under `/api`, speak JSON and return the same envelope:

```json
{ "success": true, "message": "Operation completed successfully", "data": {}, "timestamp": "2026-12-13T19:15:00+06:00" }
```

Errors:

```json
{ "success": false, "message": "Validation failed", "errors": ["title is required"], "timestamp": "..." }
```

## Status codes

| Code | Meaning |
|---|---|
| 200 / 201 | OK / created |
| 400 | Validation failed or bad JSON (`errors` lists every problem) |
| 401 | Not signed in / wrong credentials |
| 403 | Wrong role, not your course, or missing CSRF token |
| 404 | Record or endpoint not found |
| 409 | Academic rule broken (credit limit, capacity, clash, prerequisite, workflow order) |
| 429 | Too many login attempts or AI messages |
| 502 / 503 | AI provider failed / AI not configured |
| 500 | Unexpected server error (details only in the server log) |

## Authentication and CSRF

1. `POST /api/auth/login` with `{"username":"student","password":"student123"}`. The server sets an HttpOnly cookie `CAMPUSMATE_SESSION` and returns `data.csrfToken`.
2. Send the cookie with every request. For every **POST, PUT and DELETE** also send the header `X-CSRF-Token: <csrfToken>`.
3. `GET /api/auth/me` returns the current user and a fresh `csrfToken`.

Roles are checked on the server for every endpoint. Teachers can only touch their own courses; students only their own data.

## Endpoints

### Authentication  
Role: **Public / any**

| Method | Path |
|---|---|
| GET | `/api/health` |
| POST | `/api/auth/login` |
| POST | `/api/auth/logout` |
| GET | `/api/auth/me` |
| POST | `/api/auth/change-password` |

### Common (any signed-in user)  
Role: **Any role**

| Method | Path |
|---|---|
| GET | `/api/announcements` |
| GET | `/api/notifications` |
| POST | `/api/notifications/{id}/read` |
| POST | `/api/notifications/read-all` |
| DELETE | `/api/notifications/{id}` |
| GET | `/api/reminders` |
| POST | `/api/reminders` |
| PUT | `/api/reminders/{id}` |
| POST | `/api/reminders/{id}/toggle` |
| DELETE | `/api/reminders/{id}` |
| GET | `/api/search` |
| GET | `/api/lookups` |

### Student  
Role: **STUDENT**

| Method | Path |
|---|---|
| GET | `/api/student/dashboard` |
| GET | `/api/student/profile` |
| GET | `/api/student/courses` |
| GET | `/api/courses` |
| GET | `/api/courses/{id}` |
| GET | `/api/student/enrollments` |
| POST | `/api/student/enrollments` |
| DELETE | `/api/student/enrollments/{id}` |
| GET | `/api/student/attendance` |
| GET | `/api/student/examinations` |
| GET | `/api/student/assignments` |
| PUT | `/api/student/assignments/{id}/progress` |
| GET | `/api/student/results` |
| GET | `/api/student/routine` |
| POST | `/api/student/cgpa/simulate` |
| GET | `/api/student/cgpa/plans` |
| POST | `/api/student/cgpa/plans` |
| DELETE | `/api/student/cgpa/plans/{id}` |
| GET | `/api/student/teacher-evaluations` |
| POST | `/api/student/teacher-evaluations` |
| GET | `/api/student/automation` |
| POST | `/api/student/automation/run` |

### Teacher  
Role: **TEACHER**

| Method | Path |
|---|---|
| GET | `/api/teacher/dashboard` |
| GET | `/api/teacher/courses` |
| GET | `/api/teacher/courses/{id}/students` |
| GET | `/api/teacher/routine` |
| GET | `/api/teacher/attendance` |
| POST | `/api/teacher/attendance` |
| GET | `/api/teacher/assignments` |
| POST | `/api/teacher/assignments` |
| PUT | `/api/teacher/assignments/{id}` |
| DELETE | `/api/teacher/assignments/{id}` |
| GET | `/api/teacher/assignments/{id}/submissions` |
| GET | `/api/teacher/examinations` |
| POST | `/api/teacher/examinations` |
| PUT | `/api/teacher/examinations/{id}` |
| DELETE | `/api/teacher/examinations/{id}` |
| GET | `/api/teacher/marks` |
| POST | `/api/teacher/marks` |
| POST | `/api/teacher/marks/submit` |
| GET | `/api/teacher/performance` |
| GET | `/api/teacher/announcements` |
| POST | `/api/teacher/announcements` |
| DELETE | `/api/teacher/announcements/{id}` |
| GET | `/api/teacher/evaluations` |

### Admin  
Role: **ADMIN**

| Method | Path |
|---|---|
| GET | `/api/admin/dashboard` |
| GET | `/api/admin/students` |
| POST | `/api/admin/students` |
| PUT | `/api/admin/students/{id}` |
| DELETE | `/api/admin/students/{id}` |
| GET | `/api/admin/teachers` |
| POST | `/api/admin/teachers` |
| PUT | `/api/admin/teachers/{id}` |
| DELETE | `/api/admin/teachers/{id}` |
| POST | `/api/admin/users/{id}/reset-password` |
| GET | `/api/admin/departments` |
| POST | `/api/admin/departments` |
| PUT | `/api/admin/departments/{id}` |
| DELETE | `/api/admin/departments/{id}` |
| GET | `/api/admin/programs` |
| POST | `/api/admin/programs` |
| PUT | `/api/admin/programs/{id}` |
| DELETE | `/api/admin/programs/{id}` |
| GET | `/api/admin/semesters` |
| POST | `/api/admin/semesters` |
| PUT | `/api/admin/semesters/{id}` |
| DELETE | `/api/admin/semesters/{id}` |
| GET | `/api/admin/courses` |
| POST | `/api/admin/courses` |
| PUT | `/api/admin/courses/{id}` |
| DELETE | `/api/admin/courses/{id}` |
| GET | `/api/admin/routine` |
| GET | `/api/admin/enrollments` |
| POST | `/api/admin/enrollments` |
| POST | `/api/admin/enrollments/{id}/approve` |
| POST | `/api/admin/enrollments/{id}/reject` |
| DELETE | `/api/admin/enrollments/{id}` |
| GET | `/api/admin/examinations` |
| POST | `/api/admin/examinations` |
| PUT | `/api/admin/examinations/{id}` |
| DELETE | `/api/admin/examinations/{id}` |
| GET | `/api/admin/assignments` |
| DELETE | `/api/admin/assignments/{id}` |
| GET | `/api/admin/marks` |
| POST | `/api/admin/marks/approve` |
| POST | `/api/admin/marks/return` |
| POST | `/api/admin/marks/publish` |
| GET | `/api/admin/results/preview` |
| POST | `/api/admin/results/publish` |
| GET | `/api/admin/announcements` |
| POST | `/api/admin/announcements` |
| DELETE | `/api/admin/announcements/{id}` |
| GET | `/api/admin/settings` |
| PUT | `/api/admin/settings` |
| GET | `/api/admin/audit-logs` |
| GET | `/api/admin/export/{entity}` |
| POST | `/api/admin/import/students` |
| POST | `/api/admin/backup` |
| GET | `/api/admin/roles` |
| GET | `/api/admin/teacher-evaluations` |
| GET | `/api/admin/automation` |
| POST | `/api/admin/automation/run` |

### AI  
Role: **Any role**

| Method | Path |
|---|---|
| GET | `/api/ai/status` |
| POST | `/api/ai/chat` |
| GET | `/api/ai/conversations` |
| GET | `/api/ai/conversations/{id}` |
| DELETE | `/api/ai/conversations/{id}` |
| DELETE | `/api/ai/conversations` |
| GET | `/api/ai/usage` |

## Example request bodies

**Enroll** `POST /api/student/enrollments`
```json
{ "courseId": "CRS-0013" }
```
**Assignment progress** `PUT /api/student/assignments/{id}/progress`
```json
{ "status": "SUBMITTED", "submissionText": "https://github.com/me/linked-list" }
```
**CGPA what-if** `POST /api/student/cgpa/simulate`
```json
{ "entries": [ { "title": "DS", "credits": 3, "grade": "A+" } ], "targetCgpa": 3.8 }
```
**Attendance** `POST /api/teacher/attendance`
```json
{ "courseId": "CRS-0006", "date": "2026-12-13", "topic": "Binary trees", "records": { "USR-0006": "PRESENT", "USR-0007": "LATE" } }
```
**Exam** `POST /api/teacher/examinations`
```json
{ "courseId": "CRS-0006", "type": "QUIZ", "title": "Quiz 3", "date": "2027-01-05", "startTime": "10:00", "endTime": "10:30", "venue": "Room 402", "totalMarks": 10, "instructions": "Trees", "published": true }
```
**Marks draft** `POST /api/teacher/marks` (then `POST /api/teacher/marks/submit` with courseId, component, title)
```json
{ "courseId": "CRS-0006", "component": "QUIZ", "title": "Quiz 2", "total": 10, "entries": [ { "studentId": "USR-0006", "obtained": 8.5 } ] }
```
**Approve / publish marks** `POST /api/admin/marks/approve` then `/publish`
```json
{ "courseId": "CRS-0006", "component": "QUIZ", "title": "Quiz 2" }
```
**Course** `POST /api/admin/courses`
```json
{ "code": "CSE-101", "title": "Intro to CS", "credits": 3, "capacity": 40, "semesterId": "SEM-0002", "departmentId": "DEP-0001", "teacherId": "USR-0002", "policy": "OPEN", "prerequisites": [], "slots": [ { "day": "SUNDAY", "start": "08:30", "end": "10:00", "room": "Room 101" } ] }
```
**Import students** `POST /api/admin/import/students`
```json
{ "csv": "studentId,fullName,username,email,password,departmentCode\n2024-1-60-050,Arif,arif,arif@x.edu,welcome1,CSE", "dryRun": true }
```
**AI chat** `POST /api/ai/chat` (omit conversationId to start a new chat)
```json
{ "conversationId": "CNV-0001", "message": "Plan my study week" }
```
The reply contains `message.actions`: every tool the AI used, e.g. `{ "label": "Saved study plan (5 sessions)", "writes": true, "ok": true }`.
