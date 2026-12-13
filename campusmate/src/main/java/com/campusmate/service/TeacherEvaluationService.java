package com.campusmate.service;

import com.campusmate.exception.BusinessRuleException;
import com.campusmate.exception.NotFoundException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.*;
import com.campusmate.repository.Repositories;
import com.campusmate.util.Validator;
import java.util.*;
import java.util.stream.Collectors;

/** Anonymous teacher evaluation by students. */
public class TeacherEvaluationService {
    private final Repositories repos;
    private final CourseService courses;

    public TeacherEvaluationService(Repositories repos, CourseService courses) {
        this.repos = repos;
        this.courses = courses;
    }

    public List<JsonObject> eligible(Student s) {
        Set<String> done = repos.teacherEvaluations.findWhere(e -> s.getId().equals(e.getStudentId())).stream()
                .map(TeacherEvaluation::getCourseId).collect(Collectors.toSet());
        return courses.views(courses.enrolledCourses(s.getId()).stream().filter(c -> c.getTeacherId() != null).collect(Collectors.toList()))
                .stream().peek(o -> o.put("evaluated", done.contains(o.getString("id")))).collect(Collectors.toList());
    }

    public TeacherEvaluation submit(Student s, JsonObject body) {
        Validator v = new Validator(body);
        String courseId = v.requiredString("courseId", 1, 40);
        int rating = v.requiredInt("rating", 1, 5);
        String comment = v.optionalString("comment", 1000);
        v.throwIfInvalid();
        Course c = courses.enrolledCourses(s.getId()).stream().filter(x -> x.getId().equals(courseId)).findFirst()
                .orElseThrow(() -> new NotFoundException("Course"));
        if (repos.teacherEvaluations.findFirst(e -> e.getStudentId().equals(s.getId()) && e.getCourseId().equals(courseId)).isPresent()) {
            throw new BusinessRuleException("You already evaluated this course's teacher");
        }
        TeacherEvaluation e = new TeacherEvaluation();
        e.setStudentId(s.getId()); e.setCourseId(courseId); e.setTeacherId(c.getTeacherId()); e.setRating(rating);
        e.setComment(comment == null ? "" : comment);
        return repos.teacherEvaluations.save(e);
    }

    /** Aggregated, anonymous feedback (no student ids). */
    public List<JsonObject> summary(String teacherIdOrNull) {
        Map<String, List<TeacherEvaluation>> byTeacher = repos.teacherEvaluations.findAll().stream()
                .filter(e -> teacherIdOrNull == null || teacherIdOrNull.equals(e.getTeacherId()))
                .collect(Collectors.groupingBy(TeacherEvaluation::getTeacherId));
        List<JsonObject> out = new ArrayList<>();
        for (Map.Entry<String, List<TeacherEvaluation>> e : byTeacher.entrySet()) {
            double avg = e.getValue().stream().mapToInt(TeacherEvaluation::getRating).average().orElse(0);
            out.add(JsonObject.of("teacherId", e.getKey(), "teacherName", repos.users.nameOf(e.getKey()),
                    "count", e.getValue().size(), "average", Math.round(avg * 10) / 10.0,
                    "comments", e.getValue().stream().map(TeacherEvaluation::getComment).filter(c -> c != null && !c.isBlank()).collect(Collectors.toList())));
        }
        return out;
    }
}
