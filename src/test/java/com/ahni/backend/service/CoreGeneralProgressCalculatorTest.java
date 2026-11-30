package com.ahni.backend.service;

import com.ahni.backend.domain.*;
import com.ahni.backend.entity.*;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.assertThat;

class CoreGeneralProgressCalculatorTest {
    private final Student student = new Student(UUID.randomUUID(), "test@inha.edu", 2024, EnrollmentStatus.ENROLLED, "학생");

    @Test
    void designatedFourMayShareAreasAndRetiredCoursesStillCount() throws Exception {
        var result = CoreGeneralProgressCalculator.calculate(policy("소프트웨어융합공학과", 2024), passed("GED3018", "GED3015", "GED5004", "GED5003"));
        assertThat(result.met()).isTrue();
        assertThat(result.designated().met()).isTrue();
        assertThat(result.designated().completedCourseCount()).isEqualTo(4);
        assertThat(result.areas().met()).isFalse();
    }

    @Test
    void allApprovedCohortsUseFourAreasWithSoftware24RestrictedTo2356() throws Exception {
        var manifest = new ObjectMapper().readTree(Files.readString(Path.of("data/graduation/2026-11-25/primary-policies.json")));
        for (var row : manifest.path("policies")) {
            String name = row.path("department").asText(); int year = row.path("admissionYear").asInt();
            var result = CoreGeneralProgressCalculator.calculate(policy(name, year), passed("GED1001", "GED2001", "GED3001", "GED4001"));
            boolean restricted = name.equals("소프트웨어융합공학과") && year >= 2024;
            assertThat(result.areas().met()).as(name + year).isEqualTo(!restricted);
            assertThat(result.areas().allowedAreas()).isEqualTo(restricted ? List.of(2,3,5,6) : List.of(1,2,3,4,5,6));
            assertThat(CoreGeneralProgressCalculator.calculate(policy(name, year), passed("GED2001", "GED3001", "GED5001", "GED6001")).met()).isTrue();
        }
    }

    @Test
    void cannotMixRoutesOrCountRepeatedAreasOrSimilarCodes() throws Exception {
        var result = CoreGeneralProgressCalculator.calculate(policy("금융투자학과", 2024), passed("GED3018", "GED3015", "GED5003", "GED2001"));
        assertThat(result.designated().completedCourseCount()).isEqualTo(3);
        assertThat(result.areas().completedAreas()).containsExactly(2,3,5);
        assertThat(result.met()).isFalse();
        assertThat(CoreGeneralProgressCalculator.calculate(policy("금융투자학과", 2024), passed("GED1001X", "GED200", "GED7001", "GEB3001")).met()).isFalse();
    }

    @Test
    void fourDistinctCoursesAndAreasStillNeedTwelveCredits() throws Exception {
        var grades = new ArrayList<StudentGrade>();
        for (String code : List.of("GED3018", "GED4009", "GED5004", "GED3015")) grades.add(grade(code, "2", GradeCode.P));
        var result = CoreGeneralProgressCalculator.calculate(policy("금융투자학과", 2024), grades);
        assertThat(result.designated().credits().completed()).isEqualByComparingTo("8");
        assertThat(result.met()).isFalse();
        var same = grade("GED3018", "3", GradeCode.P);
        assertThat(CoreGeneralProgressCalculator.calculate(policy("금융투자학과", 2024), List.of(same,same,same,same)).designated().completedCourseCount()).isEqualTo(1);
        var areas = CoreGeneralProgressCalculator.calculate(policy("금융투자학과", 2024), passed("GED1001", "GED1002", "GED2001", "GED3001", "GED4001")).areas();
        assertThat(areas.credits().completed()).isEqualByComparingTo("12");
        assertThat(areas.met()).isTrue();
    }

    @Test
    void extraCoursesInOneAreaCannotSupplyMissingAreaCredits() throws Exception {
        var grades = new ArrayList<StudentGrade>();
        for (String code : List.of("GED1001", "GED2001", "GED3001", "GED4001")) grades.add(grade(code,"2",GradeCode.P));
        grades.add(grade("GED1002","3",GradeCode.P));
        var result = CoreGeneralProgressCalculator.calculate(policy("금융투자학과",2024),grades);
        assertThat(result.areas().completedAreas()).hasSize(4);
        assertThat(result.areas().credits().completed()).isEqualByComparingTo("9");
        assertThat(result.met()).isFalse();
    }

    @Test
    void failedRetakeReplacesPassAndPAndRplCount() throws Exception {
        var grades = new ArrayList<>(passed("GED2001", "GED3001", "GED5001"));
        var old = grade("GED6001", "3", GradeCode.A_PLUS);
        grades.add(old);
        grades.add(new StudentGrade(student, old.getCourse(), 2026, AcademicTerm.FIRST, GradeCode.F, new BigDecimal("3"), false, old));
        grades.add(grade("GED6002", "3", GradeCode.NP));
        assertThat(CoreGeneralProgressCalculator.calculate(policy("금융투자학과", 2024), grades).met()).isFalse();
        var course = new Course(null,"GED6003","선이수",new BigDecimal("3"),CourseCategory.GENERAL_EDUCATION);
        grades.add(new StudentGrade(student,course,2025,AcademicTerm.FIRST,null,new BigDecimal("3"),true,null));
        assertThat(CoreGeneralProgressCalculator.calculate(policy("금융투자학과", 2024), grades).met()).isTrue();
    }

    @Test
    void legacyAndUnknownPoliciesHaveNoImplicitCoreRule() {
        var legacy = new GraduationRequirement(new Department("소프트웨어융합공학과"),2024,MajorType.PRIMARY,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,"기존",null);
        assertThat(CoreGeneralProgressCalculator.calculate(legacy,List.of())).isNull();
        legacy.markEvaluationIncomplete("{\"importBatch\":\"future\"}");
        assertThat(CoreGeneralProgressCalculator.calculate(legacy,List.of())).isNull();
    }

    static GraduationRequirement policy(String name, int year) throws Exception {
        var manifest = new ObjectMapper().readTree(Files.readString(Path.of("data/graduation/2026-11-25/primary-policies.json")));
        for (var row : manifest.path("policies")) {
            if (row.path("department").asText().equals(name) && row.path("admissionYear").asInt() == year) {
                var policy = new GraduationRequirement(new Department(name),year,MajorType.PRIMARY,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,"HWP",null);
                policy.markEvaluationIncomplete(row.path("details").toString()); return policy;
            }
        }
        throw new IllegalArgumentException("No approved policy");
    }
    private List<StudentGrade> passed(String... codes) { return Arrays.stream(codes).map(code -> grade(code,"3",GradeCode.P)).toList(); }
    private StudentGrade grade(String code, String credit, GradeCode grade) {
        return new StudentGrade(student,new Course(null,code,code,new BigDecimal(credit),CourseCategory.GENERAL_EDUCATION),2025,AcademicTerm.FIRST,grade,new BigDecimal(credit),false,null);
    }
}
