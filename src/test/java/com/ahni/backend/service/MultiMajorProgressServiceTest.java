package com.ahni.backend.service;
import com.ahni.backend.domain.*;
import com.ahni.backend.entity.*;
import com.ahni.backend.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MultiMajorProgressServiceTest {
    @Mock StudentRepository students; @Mock StudentMajorRepository majors; @Mock StudentGradeRepository grades;
    @Mock GraduationRequirementRepository policies; @Mock RequiredCourseRepository required; @Mock CurriculumCourseRepository curricula;
    @InjectMocks MultiMajorProgressService service;
    final UUID userId=UUID.randomUUID();
    Student student;
    @BeforeEach void setup(){student=new Student(userId,"student@inha.edu",2023,EnrollmentStatus.ENROLLED,"학생");when(students.findByAuthUserId(userId)).thenReturn(Optional.of(student));}
    private StudentMajor primary(){return new StudentMajor(student,new Department("확인되지않은주전공"),MajorType.PRIMARY);}
    private StudentMajor major(String dept,MajorType type,Integer year){var m=new StudentMajor(student,new Department(dept),type);if(year!=null)m.setAdmissionPeriod(year,AcademicTerm.FIRST);return m;}
    private void data(List<StudentMajor> list,List<StudentGrade> attempts){when(majors.findAllByStudentAndDeletedAtIsNull(student)).thenReturn(list);when(grades.findAllByStudent(student)).thenReturn(attempts);}
    @Test void missingAdmissionDoesNotUseStudentEntryYear(){
        data(List.of(primary(),major("소프트웨어융합공학과",MajorType.DOUBLE_MAJOR,null)),List.of());
        var r=service.getProgress(userId);assertThat(r.majors().get(1).status()).isEqualTo("ADMISSION_REQUIRED");assertThat(r.majors().get(1).prerequisites()).isEmpty();assertThat(r.requirementsMet()).isFalse();
    }
    @Test void softwareUsesAcceptanceYearRatherThanEntryYear(){
        for(int year:List.of(2024,2025)){
            data(List.of(primary(),major("소프트웨어융합공학과",MajorType.DOUBLE_MAJOR,year)),List.of());
            var r=service.getProgress(userId).majors().get(1);
            assertThat(r.departmentCredits().required()).isEqualByComparingTo("39");
            assertThat(r.prerequisites()).extracting(p->p.code()).containsExactlyElementsOf(year==2024?List.of("ITC1201","ITC1202","ITC2207","ITC2209","ACE1312","ACE2105"):List.of("ITC3409","ITC3604","ITC4605","ITC3410","ITC1912","ITC2905"));
        }
    }
    @Test void minorHasFourSoftwarePrerequisitesInsteadOfSix(){
        data(List.of(primary(),major("소프트웨어융합공학과",MajorType.MINOR,2025)),List.of());
        var r=service.getProgress(userId).majors().get(1);assertThat(r.prerequisites()).hasSize(4);assertThat(r.departmentCredits().required()).isEqualByComparingTo("21");
    }
    @Test void mechaHasSixRequiredCoursesAndUnknownDepartmentsRemainExplicit(){
        data(List.of(primary(),major("메카트로닉스공학과",MajorType.MINOR,null)),List.of());
        assertThat(service.getProgress(userId).majors().get(1).prerequisites()).hasSize(6);
        data(List.of(primary(),major("산업경영학과",MajorType.MINOR,null)),List.of());
        var r=service.getProgress(userId).majors().get(1);assertThat(r.status()).isEqualTo("POLICY_UNAVAILABLE");assertThat(r.departmentCredits()).isNull();assertThat(r.met()).isFalse();
    }
    @Test void missingPublishedYearCannotBeCountedAsMajorAndSharedCourseIsFlagged(){
        var first=primary();var second=major("메카트로닉스공학과",MajorType.DOUBLE_MAJOR,null);
        var c=new Course(null,"MCT1602","컴퓨터프로그래밍",new BigDecimal("3"),CourseCategory.MAJOR);
        var g=new StudentGrade(student,c,2025,AcademicTerm.FIRST,GradeCode.P,new BigDecimal("3"),false,null);
        data(List.of(first,second),List.of(g));
        when(curricula.findPublishedRecognitionLinks(anyList(),anyList())).thenReturn(List.of());
        assertThat(service.getProgress(userId).majors().get(1).departmentCredits().completed()).isEqualByComparingTo("0");
        var links=new ArrayList<CurriculumCourse>();
        for(var m:List.of(first,second)){var curriculum=new Curriculum(m.getDepartment(),2025,"공식",null);curriculum.setPublished(true);links.add(new CurriculumCourse(curriculum,c,CurriculumDivision.MAJOR_REQUIRED,null,null,null,null,null,null));}
        when(curricula.findPublishedRecognitionLinks(anyList(),anyList())).thenReturn(links);
        var r=service.getProgress(userId);assertThat(r.total().completed()).isEqualByComparingTo("3");assertThat(r.overlapCourseCodes()).containsExactly("MCT1602");assertThat(r.requirementsMet()).isFalse();
    }
    @Test void primaryMinimumIsReducedWithoutChangingTheStoredPolicy() throws Exception {
        var policy=GraduationPolicyEvaluatorTest.policy("금융투자학과",2023);
        var first=new StudentMajor(student,policy.getDepartment(),MajorType.PRIMARY);var second=major("메카트로닉스공학과",MajorType.DOUBLE_MAJOR,null);
        var attempts=GraduationPolicyEvaluatorTest.completeGrades(policy,student);data(List.of(first,second),attempts);
        when(policies.findByDepartmentAndAdmissionYearAndMajorType(policy.getDepartment(),2023,MajorType.PRIMARY)).thenReturn(Optional.of(policy));
        when(required.findAllActiveByGraduationRequirement(policy)).thenReturn(GraduationPolicyEvaluatorTest.assignments(policy));
        when(curricula.findPublishedRecognitionLinks(anyList(),anyList())).thenReturn(GraduationPolicyEvaluatorTest.recognitionLinks(policy,attempts));
        var r=service.getProgress(userId).majors().getFirst();assertThat(r.departmentCredits().required()).isEqualByComparingTo("39");assertThat(policy.getMinDepartmentCredit()).isEqualByComparingTo("65");
    }
    @Test void fullySatisfiedIndependentMajorsCanCompleteWithoutDoubleCounting() throws Exception {
        var policy=GraduationPolicyEvaluatorTest.policy("금융투자학과",2023);
        var primaryMajor=new StudentMajor(student,policy.getDepartment(),MajorType.PRIMARY);
        var secondary=major("메카트로닉스공학과",MajorType.DOUBLE_MAJOR,null);
        var primaryGrades=GraduationPolicyEvaluatorTest.completeGrades(policy,student);
        var attempts=new ArrayList<>(primaryGrades);
        var links=new ArrayList<>(GraduationPolicyEvaluatorTest.recognitionLinks(policy,primaryGrades));
        var target=new Curriculum(secondary.getDepartment(),2026,"공식",null);target.setPublished(true);
        for(String code:List.of("MCT1602","MCT2101","MCT2102","MCT2103","MCT2601","MCT9006","MCT9999")){
            var value=new BigDecimal(code.equals("MCT9999")?"21":"3");
            var course=new Course(null,code,code,value,CourseCategory.MAJOR);
            attempts.add(new StudentGrade(student,course,2026,AcademicTerm.FIRST,GradeCode.P,value,false,null));
            links.add(new CurriculumCourse(target,course,code.equals("MCT9999")?CurriculumDivision.MAJOR_ELECTIVE:CurriculumDivision.MAJOR_REQUIRED,null,null,null,null,null,null));
        }
        data(List.of(primaryMajor,secondary),attempts);
        when(policies.findByDepartmentAndAdmissionYearAndMajorType(policy.getDepartment(),2023,MajorType.PRIMARY)).thenReturn(Optional.of(policy));
        when(required.findAllActiveByGraduationRequirement(policy)).thenReturn(GraduationPolicyEvaluatorTest.assignments(policy));
        when(curricula.findPublishedRecognitionLinks(anyList(),anyList())).thenReturn(links);
        var result=service.getProgress(userId);
        assertThat(result.requirementsMet()).isTrue();assertThat(result.total().completed()).isEqualByComparingTo("165");assertThat(result.overlapCourseCodes()).isEmpty();
        attempts.removeIf(g->g.getCourse().getCode().equals("MCT9006"));
        var elective=new Course(null,"MCT9998","추가선택",new BigDecimal("3"),CourseCategory.MAJOR);
        attempts.add(new StudentGrade(student,elective,2026,AcademicTerm.FIRST,GradeCode.P,new BigDecimal("3"),false,null));
        links.add(new CurriculumCourse(target,elective,CurriculumDivision.MAJOR_ELECTIVE,null,null,null,null,null,null));
        var incomplete=service.getProgress(userId);
        assertThat(incomplete.majors().get(1).departmentCredits().met()).isTrue();
        assertThat(incomplete.requirementsMet()).isFalse();
    }
    @Test void noMultiMajorKeepsSinglePrimaryFlow(){data(List.of(primary()),List.of());assertThat(service.getProgress(userId).applicable()).isFalse();}
}
