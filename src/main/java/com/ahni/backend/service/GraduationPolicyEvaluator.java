package com.ahni.backend.service;

import com.ahni.backend.domain.GradeCode;
import com.ahni.backend.dto.*;
import com.ahni.backend.entity.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

final class GraduationPolicyEvaluator {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final JsonNode RULES = load();
    private static final String HISTORY_REVIEW = "휴학·복학·재입학에 따른 필수과목 면제는 학적 이력 확인이 필요합니다. 미충족 항목을 자동 면제하지 않습니다.";

    private GraduationPolicyEvaluator() { }

    static Result evaluate(GraduationRequirement requirement, List<RequiredCourse> assignments, List<StudentGrade> grades) {
        if (requirement.getMajorType() != MajorType.PRIMARY || requirement.getPolicyDetails() == null) return null;
        var details = MAPPER.readTree(requirement.getPolicyDetails());
        if (!"primary-hwp-2026-11-25".equals(details.path("importBatch").asText()) || !"SINGLE_PRIMARY_ONLY".equals(details.path("scope").asText())) return null;
        for (var policy : RULES.path("policies")) {
            if (policy.path("department").asText().equals(requirement.getDepartment().getName())
                && policy.path("admissionYear").asInt() == requirement.getAdmissionYear() && matches(policy, requirement, assignments)) {
                return calculate(policy, requirement, grades);
            }
        }
        return null;
    }

    private static boolean matches(JsonNode policy, GraduationRequirement requirement, List<RequiredCourse> assignments) {
        var min = policy.path("minimums");
        if (min.path("total").decimalValue().compareTo(requirement.getMinTotalCredit()) != 0
            || min.path("department").decimalValue().compareTo(requirement.getMinDepartmentCredit()) != 0
            || min.path("general").decimalValue().compareTo(requirement.getMinGeneralCredit()) != 0
            || min.path("foundation").decimalValue().compareTo(requirement.getMinFoundationCredit()) != 0) return false;
        Set<String> expected = new HashSet<>();
        for (var r : policy.path("expectedFixed")) expected.add(r.path("code").asText() + ":" + r.path("category").asText());
        Set<String> actual = assignments.stream().map(r -> r.getCourse().getCode() + ":" + r.getCategory().name()).collect(Collectors.toSet());
        return assignments.size() == expected.size() && expected.equals(actual);
    }

    private static Result calculate(JsonNode policy, GraduationRequirement requirement, List<StudentGrade> grades) {
        List<StudentGrade> passed = GradeSummaryCalculator.effectiveAttempts(grades).stream()
            .filter(g -> g.isRpl() || (g.getGradeCode() != GradeCode.F && g.getGradeCode() != GradeCode.NP)).toList();
        var rows = new ArrayList<GraduationPolicyProgressResponse.Requirement>();
        for (var rule : policy.path("requirements")) {
            var candidates = new ArrayList<String>();
            var matching = new ArrayList<StudentGrade>();
            for (var accepted : rule.path("accepted")) {
                String code = accepted.path("code").asText(); candidates.add(code);
                matching.addAll(passed.stream().filter(g -> g.getCourse().getCode().equals(code) && g.getAcademicYear() >= accepted.path("fromYear").asInt()).toList());
            }
            // Deterministic choice; one representative supplies credit for each logical requirement.
            StudentGrade best = matching.stream().sorted(Comparator.comparing(StudentGrade::getCredit).reversed()
                .thenComparing(g -> g.getCourse().getCode()).thenComparing(StudentGrade::getEntityId)).findFirst().orElse(null);
            String code = rule.path("code").asText();
            boolean waived = rule.path("waived").asBoolean();
            BigDecimal credit = best == null || waived ? BigDecimal.ZERO : best.getCredit();
            boolean completed = waived || (best != null && credit.compareTo(rule.path("minCredit").decimalValue()) >= 0);
            rows.add(new GraduationPolicyProgressResponse.Requirement(code, rule.path("name").asText(), rule.path("group").asText(),
                List.copyOf(candidates), best == null ? null : best.getCourse().getCode(), credit.setScale(1), completed, waived));
        }
        var core = CoreGeneralProgressCalculator.calculate(requirement, grades);
        var categories = new ArrayList<GraduationPolicyProgressResponse.GeneralCategory>();
        for (String group : List.of("FOCUS", "BASIC", "TRACK", "CORE")) {
            var members = rows.stream().filter(r -> r.group().equals(group)).toList();
            BigDecimal completed = group.equals("CORE") ? coreCredit(core) : members.stream()
                .map(GraduationPolicyProgressResponse.Requirement::completedCredit).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal min = policy.path("generalMinimums").path(group).decimalValue().setScale(1);
            boolean met = completed.compareTo(min) >= 0 && (group.equals("CORE") ? core != null && core.met() : members.stream().allMatch(GraduationPolicyProgressResponse.Requirement::completed));
            categories.add(new GraduationPolicyProgressResponse.GeneralCategory(group, min, completed.setScale(1), min.subtract(completed).max(BigDecimal.ZERO), met));
        }
        boolean met = rows.stream().allMatch(GraduationPolicyProgressResponse.Requirement::completed) && categories.stream().allMatch(GraduationPolicyProgressResponse.GeneralCategory::met);
        var reviewReasons = new ArrayList<String>();
        if (!met) reviewReasons.add(HISTORY_REVIEW);
        var response = new GraduationPolicyProgressResponse(RULES.path("version").asText(), met, List.copyOf(categories), List.copyOf(rows), List.copyOf(reviewReasons));
        return new Result(response);
    }

    private static BigDecimal coreCredit(CoreGeneralProgressResponse core) {
        if (core == null) return BigDecimal.ZERO;
        // A larger incomplete route must not obscure the other route's completed four courses/areas.
        if (core.designated().met()) return core.designated().credits().completed();
        if (core.areas().met()) return core.areas().credits().completed();
        return core.designated().credits().completed().max(core.areas().credits().completed());
    }

    record Result(GraduationPolicyProgressResponse response) {
        GraduationCreditProgressResponse credits(GraduationRequirement policy, List<StudentGrade> grades, List<CurriculumCourse> links) {
            Set<String> allocated = response.requirements().stream().filter(r -> Set.of("TRACK", "FOUNDATION").contains(r.group()))
                .flatMap(r -> r.acceptedCodes().stream()).collect(Collectors.toSet());
            // The base calculator preserves annual curriculum recognition for ordinary major credits.
            var base = GraduationProgressCalculator.calculate(policy, grades.stream().filter(g -> !allocated.contains(g.getCourse().getCode())).toList(), links);
            BigDecimal track = sum("TRACK"); BigDecimal foundation = sum("FOUNDATION");
            return new GraduationCreditProgressResponse(
                progress(policy.getMinTotalCredit(), GradeSummaryCalculator.calculate(grades).completedCredits()),
                base.department(), progress(policy.getMinGeneralCredit(), base.general().completed().add(track)),
                progress(policy.getMinFoundationCredit(), foundation));
        }

        private BigDecimal sum(String group) {
            return response.requirements().stream().filter(r -> r.group().equals(group))
                .map(GraduationPolicyProgressResponse.Requirement::completedCredit).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        List<RequiredCourseProgressResponse> requiredCourses(List<RequiredCourse> assignments, List<StudentGrade> grades) {
            Map<String, GraduationPolicyProgressResponse.Requirement> byCode = response.requirements().stream().collect(Collectors.toMap(GraduationPolicyProgressResponse.Requirement::code, r -> r));
            return RequiredCourseProgressCalculator.calculate(assignments, grades).stream()
                .map(r -> {
                    var matched = byCode.get(r.course().code());
                    return matched == null ? r : new RequiredCourseProgressResponse(r.entityId(), r.category(), r.course(), matched.completed(), matched.waived(), matched.matchedCode());
                }).toList();
        }
    }

    private static CreditProgressResponse progress(BigDecimal required, BigDecimal completed) {
        return new CreditProgressResponse(required.setScale(1), completed.setScale(1), required.subtract(completed).max(BigDecimal.ZERO).setScale(1), completed.compareTo(required) >= 0);
    }

    private static JsonNode load() {
        try (var stream = GraduationPolicyEvaluator.class.getResourceAsStream("/academic-rules/primary-graduation-2026-12-01.json")) {
            if (stream == null) throw new IllegalStateException("Missing reviewed graduation rules");
            return MAPPER.readTree(stream);
        } catch (IOException ex) { throw new IllegalStateException("Cannot read reviewed graduation rules", ex); }
    }
}
