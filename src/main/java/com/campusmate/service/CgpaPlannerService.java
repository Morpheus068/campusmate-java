package com.campusmate.service;

import com.campusmate.exception.NotFoundException;
import com.campusmate.exception.ValidationException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.CgpaPlan;
import com.campusmate.model.CourseResult;
import com.campusmate.model.Student;
import com.campusmate.repository.Repositories;
import com.campusmate.service.grading.GpaCalculator;
import com.campusmate.service.grading.Grade;
import com.campusmate.service.grading.PlannedCourse;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * "What-if" GPA / CGPA planning. Works on copies only - official results are
 * read, never written.
 */
public class CgpaPlannerService {
    private final Repositories repos;
    private final ResultService results;

    public CgpaPlannerService(Repositories repos, ResultService results) {
        this.repos = repos;
        this.results = results;
    }

    public JsonObject simulate(Student s, JsonObject body) {
        List<PlannedCourse> planned = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        int row = 1;
        for (JsonObject e : body.getObjectList("entries")) {
            double credits = e.getDouble("credits", -1);
            Grade g = results.grading().gradeForLetter(e.getString("grade"));
            if (credits <= 0 || credits > 6) errors.add("Row " + row + ": credits must be between 0.5 and 6");
            if (g == null) errors.add("Row " + row + ": unknown grade '" + e.getString("grade") + "'");
            if (credits > 0 && g != null) planned.add(new PlannedCourse(e.getString("title", "Course " + row), credits, g));
            row++;
        }
        if (planned.isEmpty() && errors.isEmpty()) errors.add("Add at least one course");
        if (!errors.isEmpty()) throw new ValidationException(errors);

        List<CourseResult> official = results.officialResults(s.getId());
        double currentCgpa = GpaCalculator.gpa(official);
        double currentCredits = GpaCalculator.totalCredits(official);
        double plannedCredits = GpaCalculator.totalCredits(planned);
        double projectedGpa = GpaCalculator.gpa(planned);
        double projectedCgpa = GpaCalculator.round2((currentCgpa * currentCredits + projectedGpa * plannedCredits) / (currentCredits + plannedCredits));

        JsonObject out = JsonObject.of("currentCgpa", currentCgpa, "currentCredits", currentCredits,
                "plannedCredits", plannedCredits, "projectedGpa", projectedGpa, "projectedCgpa", projectedCgpa,
                "change", GpaCalculator.round2(projectedCgpa - currentCgpa));
        Double target = body.getDoubleOrNull("targetCgpa");
        if (target != null) {
            double required = (target * (currentCredits + plannedCredits) - currentCgpa * currentCredits) / plannedCredits;
            out.put("targetCgpa", target);
            out.put("requiredGpa", GpaCalculator.round2(required));
            out.put("targetReachable", required <= 4.0);
        }
        return out;
    }

    public List<JsonObject> plans(Student s) {
        return repos.cgpaPlans.findWhere(p -> s.getId().equals(p.getStudentId())).stream()
                .sorted(Comparator.comparing(CgpaPlan::getUpdatedAt).reversed())
                .map(CgpaPlan::toApiJson).collect(Collectors.toList());
    }

    public CgpaPlan savePlan(Student s, JsonObject body) {
        String name = body.getString("name", "").trim();
        if (name.length() < 2 || name.length() > 80) throw new ValidationException("Plan name must be 2-80 characters");
        JsonObject sim = simulate(s, body);
        CgpaPlan p = new CgpaPlan();
        p.setStudentId(s.getId());
        p.setName(name);
        p.setEntries(body.getObjectList("entries"));
        p.setProjectedGpa(sim.getDouble("projectedGpa", 0));
        p.setProjectedCgpa(sim.getDouble("projectedCgpa", 0));
        return repos.cgpaPlans.save(p);
    }

    public void deletePlan(Student s, String id) {
        if (repos.cgpaPlans.deleteWhere(p -> p.getId().equals(id) && s.getId().equals(p.getStudentId())) == 0) {
            throw new NotFoundException("Plan");
        }
    }
}
