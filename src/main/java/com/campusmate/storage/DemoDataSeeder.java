package com.campusmate.storage;

import com.campusmate.json.Json;
import com.campusmate.json.JsonObject;
import com.campusmate.model.*;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import com.campusmate.model.enums.*;
import com.campusmate.repository.Repositories;
import com.campusmate.security.PasswordHasher;
import com.campusmate.service.grading.Grade;
import com.campusmate.service.grading.GradingScheme;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Creates realistic sample data the first time the app starts, so the
 * project can be demonstrated immediately. Dates are relative to "today".
 * The data is written into the JSON files like any other data - it is not
 * kept in memory.
 */
public class DemoDataSeeder {

    private final Repositories r;
    private final PasswordHasher hasher;
    private final GradingScheme grading;
    private final Random random = new Random(42);
    private final LocalDate today = LocalDate.now();

    public DemoDataSeeder(Repositories repos, PasswordHasher hasher, GradingScheme grading) {
        this.r = repos;
        this.hasher = hasher;
        this.grading = grading;
    }

    public void seedAdminOnly() {
        Admin admin = new Admin();
        admin.setUsername("admin");
        admin.setPasswordHash(hasher.hash("admin123"));
        admin.setFullName("System Administrator");
        admin.setEmail("admin@campusmate.edu");
        admin.setAdminCode("ADM-001");
        admin.setPosition("Registrar Office");
        r.users.save(admin);
    }

    public void seed() {
        // ---------------------------------------------------- structure
        Department cse = dept("CSE", "Computer Science and Engineering", "Faculty of Science and Engineering");
        Department eee = dept("EEE", "Electrical and Electronic Engineering", "Faculty of Science and Engineering");
        dept("BBA", "Business Administration", "Faculty of Business");
        Program bscCse = program("BSC-CSE", "B.Sc. in Computer Science and Engineering", cse, 160);
        program("BSC-EEE", "B.Sc. in Electrical and Electronic Engineering", eee, 160);

        int year = today.getYear();
        boolean secondHalf = today.getMonthValue() >= 7;
        Semester previous = semester(secondHalf ? "Spring " + year : "Fall " + (year - 1),
                today.minusMonths(10), today.minusMonths(6), false);
        Semester current = semester(secondHalf ? "Fall " + year : "Spring " + year,
                today.minusMonths(3), today.plusMonths(1), true);
        current.setEnrollmentStart(today.minusDays(20));
        current.setEnrollmentEnd(today.plusDays(30));
        r.semesters.save(current);

        // ---------------------------------------------------- people
        seedAdminOnly();
        Teacher rahman = teacher("teacher", "Mahmudur Rahman", "T-1001", "Lecturer", cse, "Room 501");
        Teacher sultana = teacher("sultana", "Nusrat Sultana", "T-1002", "Assistant Professor", cse, "Room 503");
        Teacher karim = teacher("karim", "Dr. Abdul Karim", "T-1003", "Professor", cse, "Room 510");
        Teacher ahmed = teacher("ahmed", "Farhana Ahmed", "T-1004", "Senior Lecturer", cse, "Room 207");

        String[][] people = {
                {"student", "Tanvir Hasan", "2023-1-60-001"}, {"ayesha", "Ayesha Siddiqua", "2023-1-60-002"},
                {"rafi", "Rafiul Islam", "2023-1-60-003"}, {"mitu", "Sharmin Akter Mitu", "2023-1-60-004"},
                {"sakib", "Sakib Al Hasan", "2023-1-60-005"}, {"priya", "Priya Das", "2023-1-60-006"},
                {"imran", "Imran Hossain", "2023-1-60-007"}, {"nabila", "Nabila Chowdhury", "2023-1-60-008"}};
        List<Student> students = new ArrayList<>();
        for (String[] p : people) students.add(student(p[0], p[1], p[2], cse, bscCse, current));
        Student main = students.get(0);

        // ---------------------------------------------------- previous semester (official results)
        List<Course> past = List.of(
                course("CSE-111", "Structured Programming", 3, previous, rahman, "Programming in C: control flow, functions, arrays, pointers.", EnrollmentPolicy.CLOSED, List.of()),
                course("CSE-112", "Structured Programming Lab", 1.5, previous, rahman, "Hands-on C programming lab.", EnrollmentPolicy.CLOSED, List.of()),
                course("MAT-111", "Differential and Integral Calculus", 3, previous, karim, "Limits, derivatives, integrals and applications.", EnrollmentPolicy.CLOSED, List.of()),
                course("ENG-101", "English Composition", 3, previous, ahmed, "Academic reading and writing skills.", EnrollmentPolicy.CLOSED, List.of()),
                course("PHY-111", "Physics I", 3, previous, karim, "Mechanics, waves and thermodynamics.", EnrollmentPolicy.CLOSED, List.of()));
        for (Student s : students) {
            for (Course c : past) {
                enroll(s, c, EnrollmentStatus.COMPLETED);
                double pct = 55 + random.nextInt(42);
                if (s == main) pct = Math.min(96, pct + 8);
                Grade g = grading.gradeFor(pct);
                CourseResult res = new CourseResult();
                res.setCourseId(c.getId()); res.setStudentId(s.getId()); res.setSemesterId(previous.getId());
                res.setCourseCode(c.getCode()); res.setCourseTitle(c.getTitle()); res.setCredits(c.getCredits());
                res.setPercentage(pct); res.setGradeLetter(g.getLetter()); res.setGradePoint(g.getPoint());
                res.setPublished(true); res.setPublishedAt(previous.getEndDate().plusDays(14).atTime(10, 0));
                r.results.save(res);
            }
        }

        // ---------------------------------------------------- current semester
        Course ds = course("CSE-221", "Data Structures", 3, current, rahman, "Arrays, linked lists, stacks, queues, trees, graphs, hashing and their analysis.", EnrollmentPolicy.OPEN, List.of("CSE-111"),
                slot(DayOfWeek.SUNDAY, "10:00", "11:30", "Room 402"), slot(DayOfWeek.TUESDAY, "10:00", "11:30", "Room 402"));
        Course dsLab = course("CSE-222", "Data Structures Lab", 1.5, current, rahman, "Implementing data structures in C/C++.", EnrollmentPolicy.OPEN, List.of("CSE-112"),
                slot(DayOfWeek.WEDNESDAY, "14:00", "16:30", "Lab 3"));
        Course oop = course("CSE-223", "Object Oriented Programming", 3, current, sultana, "Classes, objects, encapsulation, inheritance, polymorphism, abstraction, interfaces and exception handling in Java.", EnrollmentPolicy.OPEN, List.of("CSE-111"),
                slot(DayOfWeek.SUNDAY, "11:40", "13:10", "Room 305"), slot(DayOfWeek.TUESDAY, "11:40", "13:10", "Room 305"));
        Course oopLab = course("CSE-224", "Object Oriented Programming Lab", 1.5, current, sultana, "Java lab: building OOP projects step by step.", EnrollmentPolicy.OPEN, List.of(),
                slot(DayOfWeek.THURSDAY, "14:00", "16:30", "Lab 2"));
        Course dm = course("MAT-211", "Discrete Mathematics", 3, current, karim, "Logic, sets, relations, functions, combinatorics and graph theory.", EnrollmentPolicy.OPEN, List.of(),
                slot(DayOfWeek.MONDAY, "10:00", "11:30", "Room 210"), slot(DayOfWeek.WEDNESDAY, "10:00", "11:30", "Room 210"));
        Course tw = course("ENG-201", "Technical Writing", 2, current, ahmed, "Writing reports, proposals and documentation.", EnrollmentPolicy.OPEN, List.of("ENG-101"),
                slot(DayOfWeek.MONDAY, "12:00", "13:30", "Room 110"));
        course("CSE-231", "Digital Logic Design", 3, current, karim, "Boolean algebra, combinational and sequential circuits.", EnrollmentPolicy.APPROVAL_REQUIRED, List.of(),
                slot(DayOfWeek.MONDAY, "08:30", "09:50", "Room 220"), slot(DayOfWeek.THURSDAY, "08:30", "09:50", "Room 220"));
        course("CSE-241", "Computer Architecture", 3, current, rahman, "Instruction sets, CPU design, memory hierarchy.", EnrollmentPolicy.OPEN, List.of(),
                slot(DayOfWeek.SUNDAY, "10:00", "11:30", "Room 404"), slot(DayOfWeek.TUESDAY, "10:00", "11:30", "Room 404"));
        course("CSE-311", "Database Systems", 3, current, sultana, "Relational model, SQL, normalization, transactions.", EnrollmentPolicy.OPEN, List.of("CSE-221"),
                slot(DayOfWeek.THURSDAY, "10:00", "11:30", "Room 301"));
        course("CSE-299", "Junior Design Project", 1.5, current, karim, "Team project with supervisor.", EnrollmentPolicy.CLOSED, List.of());
        Course stats = course("STA-201", "Probability and Statistics", 3, current, karim, "Probability, distributions, estimation and hypothesis testing.", EnrollmentPolicy.OPEN, List.of(),
                slot(DayOfWeek.SATURDAY, "10:00", "11:30", "Room 208"));

        List<Course> currentCourses = List.of(ds, dsLab, oop, oopLab, dm, tw);
        for (Student s : students) for (Course c : currentCourses) enroll(s, c, EnrollmentStatus.ENROLLED);
        enroll(students.get(1), stats, EnrollmentStatus.PENDING_APPROVAL);

        // ---------------------------------------------------- attendance for the last 6 weeks
        for (Course c : currentCourses) {
            List<AttendanceSession> sessions = new ArrayList<>();
            for (LocalDate d = today.minusWeeks(6); d.isBefore(today); d = d.plusDays(1)) {
                for (ClassSlot slot : c.getSlots()) {
                    if (slot.getDay() != d.getDayOfWeek()) continue;
                    AttendanceSession a = new AttendanceSession();
                    a.setCourseId(c.getId()); a.setDate(d); a.setTakenBy(c.getTeacherId());
                    a.setTopic("Lecture " + (sessions.size() + 1));
                    for (Student s : students) {
                        int roll = random.nextInt(100);
                        int presentChance = (s == main && c == dm) ? 52 : (s == main ? 84 : 80);
                        AttendanceStatus st = roll < presentChance ? AttendanceStatus.PRESENT
                                : roll < presentChance + 4 ? AttendanceStatus.LATE
                                : roll < presentChance + 7 ? AttendanceStatus.EXCUSED : AttendanceStatus.ABSENT;
                        a.getRecords().put(s.getId(), st);
                    }
                    sessions.add(a);
                }
            }
            r.attendance.saveAll(sessions);
        }

        // ---------------------------------------------------- examinations
        exam(ds, ExamType.MIDTERM, "Data Structures — Midterm", 5, "10:00", "11:30", "Room 402", 30, "Syllabus: arrays to binary trees. Bring your ID card.");
        exam(oop, ExamType.CLASS_TEST, "OOP — Class Test 2", 9, "11:40", "12:20", "Room 305", 20, "Inheritance, polymorphism and abstract classes.");
        exam(dm, ExamType.QUIZ, "Discrete Mathematics — Quiz 2", 3, "10:00", "10:30", "Room 210", 10, "Propositional logic and proofs.");
        exam(oopLab, ExamType.PRACTICAL, "OOP Lab — Practical Exam", 14, "14:00", "16:30", "Lab 2", 25, "Build a small Java project using classes and interfaces.");
        exam(tw, ExamType.FINAL, "Technical Writing — Final", 26, "12:00", "14:00", "Room 110", 40, "Covers all chapters.");
        exam(ds, ExamType.QUIZ, "Data Structures — Quiz 1", -12, "10:00", "10:30", "Room 402", 10, "Arrays and linked lists.");

        // ---------------------------------------------------- assignments
        Assignment a1 = assignment(ds, "Linked List Implementation", "Implement a singly and doubly linked list in C with insert, delete and search. Submit the GitHub link.", 2, 10);
        assignment(oop, "Library Management System (OOP)", "Design a small library system in Java using at least one abstract class, one interface, inheritance and polymorphism. Submit the repository link and a class diagram.", 4, 20);
        assignment(dm, "Problem Set 3 — Graph Theory", "Solve problems 1-12 from chapter 10.", 6, 15);
        Assignment a4 = assignment(tw, "Technical Report Draft", "First draft of your technical report (1500 words).", -2, 20);
        AssignmentProgress p1 = new AssignmentProgress();
        p1.setAssignmentId(a1.getId()); p1.setStudentId(main.getId()); p1.setStatus(AssignmentStatus.IN_PROGRESS);
        AssignmentProgress p2 = new AssignmentProgress();
        p2.setAssignmentId(a4.getId()); p2.setStudentId(main.getId()); p2.setStatus(AssignmentStatus.SUBMITTED);
        p2.setSubmissionText("https://docs.example.com/tanvir-report-draft"); p2.setSubmittedAt(LocalDateTime.now().minusDays(3));
        r.assignmentProgress.saveAll(new ArrayList<>(List.of(p1, p2)));

        // ---------------------------------------------------- marks
        marks(ds, MarkComponent.QUIZ, "Quiz 1", 10, MarkStatus.PUBLISHED, students, rahman);
        marks(oop, MarkComponent.CLASS_TEST, "Class Test 1", 20, MarkStatus.PUBLISHED, students, sultana);
        marks(dm, MarkComponent.QUIZ, "Quiz 1", 10, MarkStatus.SUBMITTED, students, karim);
        marks(ds, MarkComponent.ASSIGNMENT, "Assignment 1", 10, MarkStatus.DRAFT, students, rahman);

        // ---------------------------------------------------- announcements
        announcement("Midterm examination schedule published", "The midterm routine for " + current.getName() + " is now available. Check the Examinations page for dates, times and rooms.", AnnouncementScope.UNIVERSITY, null, null, true, true);
        announcement("Inter-university programming contest", "Registration for the CSE programming contest is open until next Thursday. Teams of three. Contact the CSE club.", AnnouncementScope.DEPARTMENT, cse.getId(), null, false, false);
        announcement("Bring your laptop to OOP class", "From next week we will code live in class. Please install JDK 17 and an IDE (IntelliJ IDEA or VS Code).", AnnouncementScope.COURSE, oop.getId(), sultana, false, false);
        announcement("Library hours extended", "During the exam period the central library is open until 10 PM.", AnnouncementScope.UNIVERSITY, null, null, false, false);

        // ---------------------------------------------------- notifications & reminders
        Notification n = new Notification();
        n.setUserId(main.getId()); n.setType(NotificationType.RESULT_PUBLISHED);
        n.setTitle("Results published"); n.setMessage("Your " + previous.getName() + " results are available.");
        n.setLink("#/student/results");
        r.notifications.save(n);
        Reminder rem = new Reminder();
        rem.setUserId(main.getId()); rem.setTitle("Buy a new notebook for DS lab");
        rem.setCategory(ReminderCategory.PERSONAL); rem.setDueAt(today.plusDays(1).atTime(18, 0));
        r.reminders.save(rem);

        seedDiuCseRoutine(cse, current);
    }

    private void seedDiuCseRoutine(Department cse, Semester current) {
        try (InputStream in = DemoDataSeeder.class.getResourceAsStream("/diu-cse-fall-2026.json")) {
            if (in == null) return;
            JsonObject root = Json.parseObject(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            List<JsonObject> items = root.getObjectList("courses");
            if (items.isEmpty()) return;

            List<User> allUsers = new ArrayList<>(r.users.findAll());
            Map<String, Teacher> byCode = new HashMap<>();
            for (User u : allUsers) {
                if (u instanceof Teacher) {
                    Teacher t = (Teacher) u;
                    if (t.getEmployeeId() != null) byCode.put(t.getEmployeeId().toUpperCase(), t);
                }
            }
            Teacher fallback = byCode.values().stream().findFirst().orElse(null);
            String pwHash = hasher.hash("teacher123");
            int addedUsers = 0;
            for (JsonObject item : items) {
                String inst = item.getString("instructor", "").trim().toUpperCase();
                if (!inst.isEmpty() && !byCode.containsKey(inst)) {
                    Teacher t = new Teacher();
                    t.setId("TCH-" + inst);
                    t.setUsername(inst.toLowerCase());
                    t.setPasswordHash(pwHash);
                    t.setFullName(inst + " (DIU CSE)");
                    t.setEmail(inst.toLowerCase() + "@diu.edu.bd");
                    t.setEmployeeId(inst);
                    t.setDesignation("Faculty Member");
                    t.setDepartmentId(cse.getId());
                    t.setOffice("DIU Smart City");
                    allUsers.add(t);
                    byCode.put(inst, t);
                    addedUsers++;
                }
            }
            if (addedUsers > 0) r.users.saveAll(allUsers);

            List<Course> allCourses = new ArrayList<>(r.courses.findAll());
            int idx = 1;
            for (JsonObject item : items) {
                String code = item.getString("code");
                String sec = item.getString("section", "A");
                String inst = item.getString("instructor", "").trim().toUpperCase();
                Teacher t = byCode.getOrDefault(inst, fallback);
                List<ClassSlot> slots = new ArrayList<>();
                boolean hasLab = false;
                for (JsonObject sl : item.getObjectList("slots")) {
                    ClassSlot cs = new ClassSlot(
                            DayOfWeek.valueOf(sl.getString("day")),
                            LocalTime.parse(sl.getString("start")),
                            LocalTime.parse(sl.getString("end")),
                            sl.getString("room", ""));
                    if (cs.getRoom().contains("LAB") || java.time.Duration.between(cs.getStart(), cs.getEnd()).toMinutes() >= 150) {
                        hasLab = true;
                    }
                    slots.add(cs);
                }
                Course c = new Course();
                c.setId("DIU-" + idx++);
                c.setCode(code);
                c.setTitle(code + (hasLab ? " (Lab)" : "") + " · " + sec);
                c.setCredits(hasLab ? 1.5 : 3.0);
                c.setDepartmentId(cse.getId());
                c.setSemesterId(current.getId());
                c.setTeacherId(t != null ? t.getId() : null);
                c.setSection(sec);
                c.setCapacity(50);
                c.setPolicy(EnrollmentPolicy.OPEN);
                c.setDescription("DIU CSE Fall 2026 · Section " + sec + (inst.isEmpty() ? "" : " · Instructor " + inst));
                c.setSlots(slots);
                allCourses.add(c);
            }
            r.courses.saveAll(allCourses);
        } catch (Exception e) {
            System.err.println("Could not seed DIU CSE routine: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------- helpers

    private Department dept(String code, String name, String faculty) {
        Department d = new Department();
        d.setCode(code); d.setName(name); d.setFaculty(faculty);
        return r.departments.save(d);
    }

    private Program program(String code, String name, Department d, int credits) {
        Program p = new Program();
        p.setCode(code); p.setName(name); p.setDepartmentId(d.getId()); p.setTotalCredits(credits);
        return r.programs.save(p);
    }

    private Semester semester(String name, LocalDate start, LocalDate end, boolean current) {
        Semester s = new Semester();
        s.setName(name); s.setStartDate(start); s.setEndDate(end); s.setCurrent(current);
        s.setEnrollmentStart(start.minusDays(14)); s.setEnrollmentEnd(start.plusDays(14));
        return r.semesters.save(s);
    }

    private Teacher teacher(String username, String name, String code, String designation, Department d, String office) {
        Teacher t = new Teacher();
        t.setUsername(username); t.setPasswordHash(hasher.hash("teacher123")); t.setFullName(name);
        t.setEmail(username + "@campusmate.edu"); t.setEmployeeId(code); t.setDesignation(designation);
        t.setDepartmentId(d.getId()); t.setOffice(office);
        r.users.save(t);
        return t;
    }

    private Student student(String username, String name, String code, Department d, Program p, Semester s) {
        Student st = new Student();
        st.setUsername(username); st.setPasswordHash(hasher.hash("student123")); st.setFullName(name);
        st.setEmail(username + "@student.campusmate.edu"); st.setStudentId(code); st.setDepartmentId(d.getId());
        st.setProgramId(p.getId()); st.setBatch("2023"); st.setSection("A"); st.setSemesterId(s.getId());
        st.setSemesterNumber(5);
        r.users.save(st);
        return st;
    }

    private ClassSlot slot(DayOfWeek day, String start, String end, String room) {
        return new ClassSlot(day, LocalTime.parse(start), LocalTime.parse(end), room);
    }

    private Course course(String code, String title, double credits, Semester s, Teacher t, String desc,
                          EnrollmentPolicy policy, List<String> prereq, ClassSlot... slots) {
        Course c = new Course();
        c.setCode(code); c.setTitle(title); c.setCredits(credits); c.setSemesterId(s.getId());
        c.setTeacherId(t.getId()); c.setDepartmentId(t.getDepartmentId()); c.setDescription(desc);
        c.setPolicy(policy); c.setPrerequisites(new ArrayList<>(prereq)); c.setSection("A"); c.setCapacity(40);
        c.setSlots(new ArrayList<>(List.of(slots)));
        return r.courses.save(c);
    }

    private void enroll(Student s, Course c, EnrollmentStatus status) {
        Enrollment e = new Enrollment();
        e.setStudentId(s.getId()); e.setCourseId(c.getId()); e.setSemesterId(c.getSemesterId()); e.setStatus(status);
        if (status != EnrollmentStatus.PENDING_APPROVAL) { e.setDecidedAt(LocalDateTime.now().minusMonths(3)); e.setDecidedBy("system"); }
        r.enrollments.save(e);
    }

    private void exam(Course c, ExamType type, String title, int inDays, String start, String end, String venue, double total, String instr) {
        Examination e = new Examination();
        e.setCourseId(c.getId()); e.setType(type); e.setTitle(title); e.setDate(today.plusDays(inDays));
        e.setStartTime(LocalTime.parse(start)); e.setEndTime(LocalTime.parse(end)); e.setVenue(venue);
        e.setTotalMarks(total); e.setInstructions(instr); e.setPublished(true); e.setCreatedBy(c.getTeacherId());
        r.examinations.save(e);
    }

    private Assignment assignment(Course c, String title, String desc, int dueInDays, double total) {
        Assignment a = new Assignment();
        a.setCourseId(c.getId()); a.setTitle(title); a.setDescription(desc);
        a.setDeadline(today.plusDays(dueInDays).atTime(23, 59)); a.setTotalMarks(total);
        a.setPublished(true); a.setCreatedBy(c.getTeacherId());
        return r.assignments.save(a);
    }

    private void marks(Course c, MarkComponent comp, String title, double total, MarkStatus status, List<Student> students, Teacher t) {
        List<Mark> list = new ArrayList<>();
        for (Student s : students) {
            Mark m = new Mark();
            m.setCourseId(c.getId()); m.setStudentId(s.getId()); m.setComponent(comp); m.setTitle(title);
            m.setTotal(total); m.setObtained(Math.round((total * (0.55 + random.nextDouble() * 0.45)) * 2) / 2.0);
            m.setStatus(status); m.setEnteredBy(t.getId());
            if (status == MarkStatus.PUBLISHED) { m.setApprovedBy("admin"); m.setPublishedAt(LocalDateTime.now().minusDays(5)); }
            list.add(m);
        }
        r.marks.saveAll(list);
    }

    private void announcement(String title, String body, AnnouncementScope scope, String targetId, Teacher author, boolean pinned, boolean important) {
        Announcement a = new Announcement();
        a.setTitle(title); a.setBody(body); a.setScope(scope); a.setTargetId(targetId);
        a.setAuthorId(author == null ? null : author.getId());
        a.setAuthorName(author == null ? "Registrar Office" : author.getFullName());
        a.setPinned(pinned); a.setImportant(important);
        r.announcements.save(a);
    }
}
