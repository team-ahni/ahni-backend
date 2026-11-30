package com.ahni.backend.service;

import com.ahni.backend.domain.CourseCategory;
import com.ahni.backend.domain.GradeCode;
import com.ahni.backend.dto.CoreGeneralProgressResponse;
import com.ahni.backend.dto.CreditProgressResponse;
import com.ahni.backend.entity.GraduationRequirement;
import com.ahni.backend.entity.MajorType;
import com.ahni.backend.entity.StudentGrade;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import tools.jackson.databind.ObjectMapper;

final class CoreGeneralProgressCalculator {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Set<String> DESIGNATED = Set.of("GED3018", "GED4009", "GED5004", "GED3015", "GED5003", "GED3002");
    private static final Set<String> DEPARTMENTS = Set.of("금융투자학과", "메카트로닉스공학과", "산업경영학과", "소프트웨어융합공학과", "반도체산업융합학과");
    private static final BigDecimal REQUIRED_CREDIT = new BigDecimal("12.0");
    private static final int REQUIRED_COUNT = 4;

    private CoreGeneralProgressCalculator() { }

    // Only the reviewed primary HWP batch defines this rule; legacy and other policies retain their behavior.
    static CoreGeneralProgressResponse calculate(GraduationRequirement requirement, List<StudentGrade> grades) {
        if (!supported(requirement)) return null;
        List<Integer> allowed = requirement.getDepartment().getName().equals("소프트웨어융합공학과") && requirement.getAdmissionYear() >= 2024
            ? List.of(2, 3, 5, 6) : List.of(1, 2, 3, 4, 5, 6);
        Map<String, BigDecimal> completed = GradeSummaryCalculator.effectiveAttempts(grades).stream()
            .filter(grade -> grade.isRpl() || (grade.getGradeCode() != GradeCode.F && grade.getGradeCode() != GradeCode.NP))
            .filter(grade -> grade.getCourse().getCategory() == CourseCategory.GENERAL_EDUCATION)
            .collect(Collectors.toMap(grade -> grade.getCourse().getCode(), StudentGrade::getCredit, BigDecimal::max));
        var designatedCredits = completed.entrySet().stream().filter(entry -> DESIGNATED.contains(entry.getKey()))
            .map(Map.Entry::getValue).toList();
        var creditA = credit(designatedCredits);
        var designated = new CoreGeneralProgressResponse.Designated(REQUIRED_COUNT, designatedCredits.size(), creditA,
            designatedCredits.size() >= REQUIRED_COUNT && creditA.met());
        Map<Integer, BigDecimal> byArea = new TreeMap<>();
        completed.forEach((code, value) -> {
            if (code.matches("GED[1-6][0-9]{3}")) {
                int area = code.charAt(3) - '0';
                if (allowed.contains(area)) byArea.merge(area, value, BigDecimal::max);
            }
        });
        var creditB = credit(new ArrayList<>(byArea.values()));
        var areas = new CoreGeneralProgressResponse.Areas(allowed, List.copyOf(byArea.keySet()), REQUIRED_COUNT, creditB,
            byArea.size() >= REQUIRED_COUNT && creditB.met());
        return new CoreGeneralProgressResponse(designated.met() || areas.met(), designated, areas);
    }

    private static boolean supported(GraduationRequirement requirement) {
        String department = requirement.getDepartment().getName();
        int year = requirement.getAdmissionYear();
        if (requirement.getMajorType() != MajorType.PRIMARY || !DEPARTMENTS.contains(department)
            || year < (department.equals("반도체산업융합학과") ? 2024 : 2022) || year > 2026
            || requirement.getPolicyDetails() == null) return false;
        var details = MAPPER.readTree(requirement.getPolicyDetails());
        return "primary-hwp-2026-11-25".equals(details.path("importBatch").asText())
            && "SINGLE_PRIMARY_ONLY".equals(details.path("scope").asText());
    }

    private static CreditProgressResponse credit(List<BigDecimal> values) {
        BigDecimal completed = values.stream().sorted(Comparator.reverseOrder()).limit(REQUIRED_COUNT)
            .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(1);
        return new CreditProgressResponse(REQUIRED_CREDIT, completed, REQUIRED_CREDIT.subtract(completed).max(BigDecimal.ZERO),
            completed.compareTo(REQUIRED_CREDIT) >= 0);
    }
}
