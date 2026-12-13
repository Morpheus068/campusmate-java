package com.campusmate.service;

import com.campusmate.exception.BusinessRuleException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.*;
import com.campusmate.model.enums.EnrollmentStatus;
import com.campusmate.model.enums.MarkStatus;
import com.campusmate.model.enums.NotificationType;
import com.campusmate.repository.Repositories;
import com.campusmate.service.grading.GpaCalculator;
import com.campusmate.service.grading.Grade;
import com.campusmate.service.grading.GradingScheme;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** Final course results, semester GPA and overall CGPA. */
public class ResultService {
    private final Repositories repos;
    private final CourseService courses;
    private final GradingScheme grading;
    private final NotificationService notifications;
    private final AuditService audit;

    public ResultService(Repositories repos, CourseService courses, GradingScheme grading,
                         NotificationService notifications, AuditService audit) {
        this.repos = repos;
        this.courses = courses;
        this.grading = grading;
        this.notifications = notifications;
        this.audit = audit;
    }

    public GradingScheme grading() { return grading; }

    public List<CourseResult> officialResults(String studentId) {
        return repos.results.findWhere(r -> studentId.equals(r.getStudentId()) && r.isPublished());
    }

    public double cgpa(String studentId) { return GpaCalculator.gpa(officialResults(studentId)); }

    /** Official transcript: results grouped by semester with GPA, plus CGPA. */
    public JsonObject transcript(Student s) {
        List<CourseResult> all = officialResults(s.getId());
        Map<String, Semester> sems = new HashMap<>();
        for (Semester sem : repos.semesters.findAll()) sems.put(sem.getId(), sem);
        Map<String, List<CourseResult>> bySem = new TreeMap<>(Comparator.comparing(
                id -> sems.containsKey(id) && sems.get(id).getStartDate() != null ? sems.get(id).getStartDate().toString() : id));
        for (CourseResult r : all) bySem.computeIfAbsent(r.getSemesterId(), k -> new ArrayList<>()).add(r);
        List<JsonObject> semesters = new ArrayList<>();
        List<CourseResult> running = new ArrayList<>();
        for (Map.Entry<String, List<CourseResult>> e : bySem.entrySet()) {
            running.addAll(e.getValue());
            Semester sem = sems.get(e.getKey());
            semesters.add(JsonObject.of("semesterId", e.getKey(), "semesterName", sem == null ? "Semester" : sem.getName(),
                    "gpa", GpaCalculator.gpa(e.getValue()), "credits", GpaCalculator.totalCredits(e.getValue()),
                    "cgpaAfter", GpaCalculator.gpa(running),
                    "courses", e.getValue().stream().sorted(Comparator.comparing(CourseResult::getCourseCode))
                            .map(CourseResult::toApiJson).collect(Collectors.toList())));
        }
        return JsonObject.of("cgpa", GpaCalculator.gpa(all), "creditsCompleted", GpaCalculator.totalCredits(all),
                "creditsEarned", GpaCalculator.earnedCredits(all), "semesters", semesters,
                "scale", grading.scale().stream().map(g -> JsonObject.of("letter", g.getLetter(), "point", g.getPoint(), "minPercent", g.getMinPercent()))
                        .collect(Collectors.toList()));
    }

    /** Preview of the final grade each student would get, from approved + published marks. */
    public List<JsonObject> preview(User admin, String courseId) {
        Course c = courses.require(courseId);
        List<JsonObject> out = new ArrayList<>();
        for (Student s : courses.studentsOf(courseId)) {
            List<Mark> ms = repos.marks.findWhere(m -> m.getStudentId().equals(s.getId()) && m.getCourseId().equals(courseId)
                    && (m.getStatus() == MarkStatus.APPROVED || m.getStatus() == MarkStatus.PUBLISHED));
            double obtained = ms.stream().mapToDouble(Mark::getObtained).sum();
            double total = ms.stream().mapToDouble(Mark::getTotal).sum();
            double pct = total == 0 ? 0 : Math.round(obtained * 1000 / total) / 10.0;
            Grade g = grading.gradeFor(pct);
            out.add(JsonObject.of("studentId", s.getId(), "code", s.getStudentId(), "name", s.getFullName(),
                    "obtained", obtained, "total", total, "percent", pct, "grade", g.getLetter(), "point", g.getPoint(),
                    "assessments", ms.size()));
        }
        return out;
    }

    /** Publishes final results of a course: creates CourseResults and marks enrollments COMPLETED. */
    public int publishCourse(User admin, String courseId) {
        Course c = courses.require(courseId);
        List<JsonObject> rows = preview(admin, courseId);
        if (rows.isEmpty()) throw new BusinessRuleException("No enrolled students in " + c.getCode());
        boolean anyMarks = rows.stream().anyMatch(r -> r.getDouble("total", 0) > 0);
        if (!anyMarks) throw new BusinessRuleException("There are no approved marks for " + c.getCode() + " yet");
        List<CourseResult> results = new ArrayList<>();
        for (JsonObject r : rows) {
            String sid = r.getString("studentId");
            CourseResult res = repos.results.findFirst(x -> x.getStudentId().equals(sid) && x.getCourseId().equals(courseId)).orElseGet(CourseResult::new);
            res.setCourseId(courseId); res.setStudentId(sid); res.setSemesterId(c.getSemesterId());
            res.setCourseCode(c.getCode()); res.setCourseTitle(c.getTitle()); res.setCredits(c.getCredits());
            res.setPercentage(r.getDouble("percent", 0)); res.setGradeLetter(r.getString("grade"));
            res.setGradePoint(r.getDouble("point", 0)); res.setPublished(true); res.setPublishedAt(LocalDateTime.now().withNano(0));
            results.add(res);
        }
        repos.results.saveAll(results);
        List<Enrollment> es = repos.enrollments.findWhere(e -> courseId.equals(e.getCourseId()) && e.getStatus() == EnrollmentStatus.ENROLLED);
        es.forEach(e -> e.setStatus(EnrollmentStatus.COMPLETED));
        repos.enrollments.saveAll(es);
        notifications.notifyMany(results.stream().map(CourseResult::getStudentId).collect(Collectors.toList()), NotificationType.RESULT_PUBLISHED,
                "Final result published: " + c.getCode(), "Your final grade for " + c.getTitle() + " is available.", "#/student/results");
        audit.log(admin, "RESULTS_PUBLISHED", "Course", courseId, c.getCode() + " (" + results.size() + " students)");
        return results.size();
    }
}
