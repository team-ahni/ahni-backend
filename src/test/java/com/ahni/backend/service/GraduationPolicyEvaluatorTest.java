package com.ahni.backend.service;

import com.ahni.backend.domain.*;
import com.ahni.backend.entity.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.assertThat;

class GraduationPolicyEvaluatorTest {
    private final Student student = new Student(UUID.randomUUID(),"test@inha.edu",2024,EnrollmentStatus.ENROLLED,"학생");

    @Test
    void approvedEnglishScopeAndMecha24FortyCredits() throws Exception {
        var mecha = evaluate("메카트로닉스공학과",2024,List.of(grade("GEB1108",3,CourseCategory.GENERAL_EDUCATION)));
        assertThat(mecha.response().requirements()).filteredOn(r -> r.code().equals("ENGLISH")).allMatch(r -> r.completed());
        assertThat(mecha.response().generalCategories()).extracting(r -> r.required()).containsExactly(new BigDecimal("2.0"),new BigDecimal("11.0"),new BigDecimal("15.0"),new BigDecimal("12.0"));
        for (String dept : List.of("금융투자학과","산업경영학과","반도체산업융합학과")) {
            var result = evaluate(dept,2024,List.of(grade("GEB1108",3,CourseCategory.GENERAL_EDUCATION)));
            assertThat(result.response().requirements()).filteredOn(r -> r.code().equals("ENGLISH")).allMatch(r -> !r.completed());
        }
    }

    @Test
    void semiconductorMissingHistoricalCodesAreSatisfiedByDocumentedSubstitutes() throws Exception {
        var result = evaluate("반도체산업융합학과",2024,List.of(grade("SEG2901",3,CourseCategory.MAJOR),grade("SEG2905",3,CourseCategory.MAJOR)));
        assertThat(result.response().requirements()).filteredOn(r -> Set.of("SEG2001","SEG2005").contains(r.code())).hasSize(2).allMatch(r -> r.completed());
    }

    @Test
    void oldGeneralSubstitutedByFoundationIsNotAlsoMajorCredit() throws Exception {
        var policy = policy("메카트로닉스공학과",2024);
        var grades = List.of(grade("MTH1901",3,CourseCategory.MAJOR));
        var result = GraduationPolicyEvaluator.evaluate(policy,assignments(policy),grades);
        var curriculum = new Curriculum(policy.getDepartment(),2026,"공식",null); curriculum.setPublished(true);
        var link = new CurriculumCourse(curriculum,grades.getFirst().getCourse(),CurriculumDivision.MAJOR_FOUNDATION,null,null,null,null,null,null);
        var credits = result.credits(policy,grades,List.of(link));
        assertThat(credits.general().completed()).isEqualByComparingTo("3");
        assertThat(credits.department().completed()).isEqualByComparingTo("0");
        assertThat(credits.total().completed()).isEqualByComparingTo("3");
    }

    @Test
    void oldGeneralCourseCanSupplyNewFoundationWithoutGeneralDoubleCounting() throws Exception {
        var policy=policy("메카트로닉스공학과",2025);
        var grades=List.of(grade("MTH1001",3,CourseCategory.GENERAL_EDUCATION));
        var credits=GraduationPolicyEvaluator.evaluate(policy,assignments(policy),grades).credits(policy,grades,List.of());
        assertThat(credits.foundation().completed()).isEqualByComparingTo("3");
        assertThat(credits.general().completed()).isEqualByComparingTo("0");
        assertThat(credits.department().completed()).isEqualByComparingTo("0");
        assertThat(credits.total().completed()).isEqualByComparingTo("3");
    }

    @Test
    void englishAndSeminarAlternativesOnlySupplyOneRequirementCredit() throws Exception {
        var result = evaluate("메카트로닉스공학과",2024,List.of(grade("GEB1107",3,CourseCategory.GENERAL_EDUCATION),grade("GEB1108",3,CourseCategory.GENERAL_EDUCATION),grade("GEB1117",2,CourseCategory.GENERAL_EDUCATION),grade("GEB1116",2,CourseCategory.GENERAL_EDUCATION)));
        assertThat(result.response().generalCategories().get(1).completed()).isEqualByComparingTo("5");
        assertThat(result.response().requirements()).filteredOn(r -> r.code().equals("GEB1116")).allMatch(r -> r.completed() && r.matchedCode()!=null);
    }

    @Test
    void databaseHciAndNetworkFamiliesRemainSeparate() throws Exception {
        var result = evaluate("소프트웨어융합공학과",2025,List.of(grade("ITC3407",3,CourseCategory.MAJOR),grade("ITC4604",3,CourseCategory.MAJOR),grade("ITC3408",3,CourseCategory.MAJOR)));
        assertThat(result.response().requirements()).filteredOn(r -> Set.of("ITC3409","ITC4605","ITC3410").contains(r.code())).hasSize(3).allMatch(r -> r.completed());
        assertThat(result.response().requirements()).filteredOn(r -> r.code().equals("ITC3604")).allMatch(r -> !r.completed());
        var legacy = evaluate("소프트웨어융합공학과",2024,List.of());
        assertThat(legacy.response().requirements()).filteredOn(r -> r.group().equals("MAJOR")).allMatch(r -> !r.waived() && !r.completed());
    }

    @Test
    void confirmedCLanguageCodeCountsFrom2025WithoutWaivingOldCohortRequirement() throws Exception {
        for (int cohort : List.of(2022, 2023, 2024)) {
            var policy = policy("소프트웨어융합공학과", cohort);
            var course = new Course(null, "ITC2212", "C언어응용", new BigDecimal("3"), CourseCategory.MAJOR);
            for (int year : List.of(2025, 2026)) {
                var grade = new StudentGrade(student, course, year, AcademicTerm.FIRST, GradeCode.P, new BigDecimal("3"), false, null);
                var result = GraduationPolicyEvaluator.evaluate(policy, assignments(policy), List.of(grade));
                assertThat(result.response().requirements()).filteredOn(r -> r.code().equals("ITC2207"))
                    .hasSize(1).allMatch(r -> r.completed() && !r.waived() && "ITC2212".equals(r.matchedCode()));
                assertThat(result.response().reviewReasons()).noneMatch(reason -> reason.contains("ITC22"));
            }
            var premature = new StudentGrade(student, course, 2024, AcademicTerm.FIRST, GradeCode.P, new BigDecimal("3"), false, null);
            assertThat(GraduationPolicyEvaluator.evaluate(policy, assignments(policy), List.of(premature)).response().requirements())
                .filteredOn(r -> r.code().equals("ITC2207")).allMatch(r -> !r.completed());
            assertThat(evaluate("소프트웨어융합공학과", cohort, List.of(grade("ITC2207", 3, CourseCategory.MAJOR))).response().requirements())
                .filteredOn(r -> r.code().equals("ITC2207")).allMatch(r -> r.completed());
        }
    }

    @Test
    void substitutionDateAndCohortDoNotLeakAcrossPolicies() throws Exception {
        var policy=policy("산업경영학과",2024);
        var future=grade("SIM2105",3,CourseCategory.MAJOR);
        var premature=new StudentGrade(student,future.getCourse(),2025,AcademicTerm.FIRST,GradeCode.P,new BigDecimal("3"),false,null);
        assertThat(GraduationPolicyEvaluator.evaluate(policy,assignments(policy),List.of(premature)).response().requirements()).filteredOn(r->r.code().equals("SIM2104")).allMatch(r->!r.completed());
        assertThat(evaluate("산업경영학과",2024,List.of(future)).response().requirements()).filteredOn(r->r.code().equals("SIM2104")).allMatch(r->r.completed());
        assertThat(evaluate("금융투자학과",2024,List.of(grade("BNF2605",3,CourseCategory.MAJOR))).response().requirements()).filteredOn(r->r.code().equals("BNF2501")).allMatch(r->!r.completed());
    }

    @Test
    void failedRetakeDoesNotSatisfyAnEquivalentRequirement() throws Exception {
        var pass=grade("ITC4604",3,CourseCategory.MAJOR);
        var failed=new StudentGrade(student,pass.getCourse(),2026,AcademicTerm.SECOND,GradeCode.F,new BigDecimal("3"),false,pass);
        var result=evaluate("소프트웨어융합공학과",2025,List.of(pass,failed));
        assertThat(result.response().requirements()).filteredOn(r->r.code().equals("ITC4605")).allMatch(r->!r.completed());
    }

    @Test
    void allTwentyThreePoliciesCanCompleteWithoutPersonalExemptions() throws Exception {
        var root=new ObjectMapper().readTree(Files.readString(Path.of("src/main/resources/academic-rules/primary-graduation-2026-12-01.json")));
        for(var row:root.path("policies")){
            var policy=policy(row.path("department").asText(),row.path("admissionYear").asInt());
            var grades=completeGrades(policy,student);
            var result=GraduationPolicyEvaluator.evaluate(policy,assignments(policy),grades);
            assertThat(result.response().met()).as(policy.getDepartment().getName()+policy.getAdmissionYear()).isTrue();
            assertThat(result.response().reviewReasons()).isEmpty();
            var credits=result.credits(policy,grades,recognitionLinks(policy,grades));
            assertThat(credits.total().met() && credits.department().met() && credits.general().met() && credits.foundation().met()).isTrue();
        }
    }

    static List<StudentGrade> completeGrades(GraduationRequirement policy,Student student) throws Exception {
        var root=new ObjectMapper().readTree(Files.readString(Path.of("src/main/resources/academic-rules/primary-graduation-2026-12-01.json")));
        var grades=new ArrayList<StudentGrade>(); BigDecimal major=BigDecimal.ZERO;
        for(var row:root.path("policies"))if(row.path("department").asText().equals(policy.getDepartment().getName())&&row.path("admissionYear").asInt()==policy.getAdmissionYear()){
            for(var r:row.path("requirements"))if(!r.path("waived").asBoolean()){
                String group=r.path("group").asText();String code=r.path("code").asText().equals("ENGLISH")?"GEB1107":r.path("code").asText();
                var category=Set.of("MAJOR","FOUNDATION").contains(group)?CourseCategory.MAJOR:CourseCategory.GENERAL_EDUCATION;
                var credit=r.path("minCredit").decimalValue();
                grades.add(new StudentGrade(student,new Course(null,code,code,credit,category),2026,AcademicTerm.FIRST,GradeCode.P,credit,false,null));
                if(group.equals("MAJOR"))major=major.add(credit);
            }
        }
        for(String code:List.of("GED2001","GED3001","GED5001","GED6001"))grades.add(new StudentGrade(student,new Course(null,code,code,new BigDecimal("3"),CourseCategory.GENERAL_EDUCATION),2026,AcademicTerm.FIRST,GradeCode.P,new BigDecimal("3"),false,null));
        int i=0;
        while(major.compareTo(new BigDecimal("65"))<0){
            var credit=new BigDecimal("65").subtract(major).min(new BigDecimal("30"));
            grades.add(new StudentGrade(student,new Course(null,"EXTRA"+(++i),"추가전공",credit,CourseCategory.MAJOR),2026,AcademicTerm.FIRST,GradeCode.P,credit,false,null));major=major.add(credit);
        }
        var remaining=new BigDecimal("126").subtract(GradeSummaryCalculator.calculate(grades).completedCredits());
        grades.add(new StudentGrade(student,new Course(null,"FREE1001","일반선택",remaining,CourseCategory.ELECTIVE),2026,AcademicTerm.FIRST,GradeCode.P,remaining,false,null));
        return grades;
    }

    static List<CurriculumCourse> recognitionLinks(GraduationRequirement policy,List<StudentGrade> grades){
        var curriculum=new Curriculum(policy.getDepartment(),2026,"공식",null);curriculum.setPublished(true);
        return grades.stream().filter(g->g.getCourse().getCategory()==CourseCategory.MAJOR)
            .map(g->new CurriculumCourse(curriculum,g.getCourse(),CurriculumDivision.MAJOR_ELECTIVE,null,null,null,null,null,null)).toList();
    }

    @Test
    void npIsExcludedAndRplCanSatisfyEnglishWithoutGeneratingWaiverCredit() throws Exception {
        var c=new Course(null,"GEB1107","영어",new BigDecimal("3"),CourseCategory.GENERAL_EDUCATION);
        var np=new StudentGrade(student,c,2026,AcademicTerm.FIRST,GradeCode.NP,new BigDecimal("3"),false,null);
        assertThat(evaluate("금융투자학과",2024,List.of(np)).response().requirements()).filteredOn(r->r.code().equals("ENGLISH")).allMatch(r->!r.completed());
        var rpl=new StudentGrade(student,c,2026,AcademicTerm.FIRST,null,new BigDecimal("3"),true,null);
        assertThat(evaluate("금융투자학과",2024,List.of(rpl)).response().requirements()).filteredOn(r->r.code().equals("ENGLISH")).allMatch(r->r.completed());
        assertThat(evaluate("소프트웨어융합공학과",2024,List.of()).response().requirements()).filteredOn(r->r.group().equals("MAJOR")).hasSize(4).allMatch(r->!r.waived() && r.completedCredit().signum()==0);
    }

    @Test
    void editedPolicyDoesNotInheritReviewedRules() throws Exception {
        var policy=policy("메카트로닉스공학과",2024);var assignments=assignments(policy);
        policy.update(new BigDecimal("130"),new BigDecimal("65"),new BigDecimal("40"),"수정",null);
        assertThat(GraduationPolicyEvaluator.evaluate(policy,assignments,List.of())).isNull();
        assertThat(GraduationPolicyEvaluator.evaluate(policy("메카트로닉스공학과",2024),List.of(),List.of())).isNull();
    }

    private GraduationPolicyEvaluator.Result evaluate(String dept,int year,List<StudentGrade> grades) throws Exception {
        var policy=policy(dept,year);return GraduationPolicyEvaluator.evaluate(policy,assignments(policy),grades);
    }
    static GraduationRequirement policy(String dept,int year) throws Exception {
        var data=new ObjectMapper().readTree(Files.readString(Path.of("data/graduation/2026-11-25/primary-policies.json")));
        for(var p:data.path("policies"))if(p.path("department").asText().equals(dept)&&p.path("admissionYear").asInt()==year){
            var r=new GraduationRequirement(new Department(dept),year,MajorType.PRIMARY,p.path("minTotalCredit").decimalValue(),p.path("minDepartmentCredit").decimalValue(),p.path("minGeneralCredit").decimalValue(),"HWP",null);
            r.setMinFoundationCredit(p.path("minFoundationCredit").decimalValue());r.markEvaluationIncomplete(p.path("details").toString());return r;
        }
        throw new IllegalArgumentException();
    }
    static List<RequiredCourse> assignments(GraduationRequirement policy) throws Exception {
        var d=new ObjectMapper().readTree(policy.getPolicyDetails());var result=new ArrayList<RequiredCourse>();
        for(var r:d.path("fixedRequirements")){
            var category=RequiredCourseCategory.valueOf(r.path("category").asText());
            var c=new Course(null,r.path("code").asText(),r.path("code").asText(),new BigDecimal("3"),category==RequiredCourseCategory.GENERAL_REQUIRED?CourseCategory.GENERAL_EDUCATION:CourseCategory.MAJOR);
            result.add(new RequiredCourse(policy,c,category));
        }
        return result;
    }
    private StudentGrade grade(String code,int credits,CourseCategory category){return new StudentGrade(student,new Course(null,code,code,BigDecimal.valueOf(credits),category),2026,AcademicTerm.FIRST,GradeCode.P,BigDecimal.valueOf(credits),false,null);}
}
