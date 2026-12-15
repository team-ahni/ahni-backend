package com.ahni.backend.service;

import com.ahni.backend.domain.*;
import com.ahni.backend.dto.*;
import com.ahni.backend.entity.*;
import com.ahni.backend.exception.StudentNotFoundException;
import com.ahni.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
@Transactional(readOnly=true)
public class MultiMajorProgressService {
    private final StudentRepository students;
    private final StudentMajorRepository majors;
    private final StudentGradeRepository grades;
    private final GraduationRequirementRepository policies;
    private final RequiredCourseRepository required;
    private final CurriculumCourseRepository curricula;
    private static final JsonNode SOURCE = loadRules("primary-graduation-2026-12-01.json");
    private static final JsonNode MULTI_RULES = loadRules("multi-major-2026-12-03.json");

    public MultiMajorProgressService(StudentRepository students, StudentMajorRepository majors, StudentGradeRepository grades,
        GraduationRequirementRepository policies, RequiredCourseRepository required, CurriculumCourseRepository curricula) {
        this.students=students;this.majors=majors;this.grades=grades;this.policies=policies;this.required=required;this.curricula=curricula;
    }

    public MultiMajorProgressResponse getProgress(UUID userId) {
        var student=students.findByAuthUserId(userId).orElseThrow(StudentNotFoundException::new);
        var active=majors.findAllByStudentAndDeletedAtIsNull(student).stream().sorted(Comparator.comparing(StudentMajor::getMajorType)).toList();
        var history=grades.findAllByStudent(student);
        var total=credit(126,GradeSummaryCalculator.calculate(history).completedCredits());
        if(active.stream().noneMatch(m->m.getMajorType()!=MajorType.PRIMARY)) return new MultiMajorProgressResponse(false,total,List.of(),List.of(),List.of(),false);
        var links=history.isEmpty()?List.<CurriculumCourse>of():curricula.findPublishedRecognitionLinks(active.stream().map(m->m.getDepartment().getEntityId()).distinct().toList(),history.stream().map(StudentGrade::getAcademicYear).distinct().toList());
        var passed=GradeSummaryCalculator.effectiveAttempts(history).stream().filter(g->g.isRpl() || g.getGradeCode()!=GradeCode.F && g.getGradeCode()!=GradeCode.NP).toList();
        var output=new ArrayList<MultiMajorProgressResponse.Major>();
        var used=new HashMap<UUID,Integer>();var codeById=new HashMap<UUID,String>();
        boolean both=active.stream().anyMatch(m->m.getMajorType()==MajorType.DOUBLE_MAJOR) && active.stream().anyMatch(m->m.getMajorType()==MajorType.MINOR);
        for(var major:active){
            var row=major.getMajorType()==MajorType.PRIMARY?primary(student,major,active,history,links,both):secondary(student,major,passed,links);
            output.add(row);
            Set<UUID> recognized=recognizedIds(major,passed,links);
            var accepted=row.prerequisites().stream().filter(GraduationPolicyProgressResponse.Requirement::completed).map(GraduationPolicyProgressResponse.Requirement::matchedCode).filter(Objects::nonNull).collect(Collectors.toSet());
            for(var g:passed)if(accepted.contains(g.getCourse().getCode()))recognized.add(g.getCourse().getEntityId());
            if(major.getMajorType()==MajorType.PRIMARY)for(var g:passed)if(g.getCourse().getCategory()==CourseCategory.GENERAL_EDUCATION)recognized.add(g.getCourse().getEntityId());
            for(var id:recognized)used.merge(id,1,Integer::sum);
            for(var g:passed)codeById.put(g.getCourse().getEntityId(),g.getCourse().getCode());
        }
        var overlap=used.entrySet().stream().filter(e->e.getValue()>1).map(e->codeById.get(e.getKey())).sorted().toList();
        var reasons=new ArrayList<String>();
        if(both)reasons.add("복수전공과 부전공을 동시에 이수할 때의 주전공 기준은 자료 확인이 필요합니다.");
        if(!overlap.isEmpty())reasons.add("같은 과목이 여러 전공 조건에 해당합니다. 전공 간 중복 인정 범위를 확인해야 하며 총학점에는 한 번만 합산합니다.");
        if(output.stream().anyMatch(m->!m.reviewReasons().isEmpty()))reasons.add("학과별 확인 필요 항목을 확인해 주세요.");
        return new MultiMajorProgressResponse(true,total,List.copyOf(output),overlap,List.copyOf(reasons),total.met() && reasons.isEmpty() && output.stream().allMatch(MultiMajorProgressResponse.Major::met));
    }

    private MultiMajorProgressResponse.Major primary(Student student,StudentMajor major,List<StudentMajor> active,List<StudentGrade> history,List<CurriculumCourse> links,boolean both){
        String name=major.getDepartment().getName();boolean doubleMajor=active.stream().anyMatch(m->m.getMajorType()==MajorType.DOUBLE_MAJOR);
        var settings=settings(name,student.getAdmissionYear());
        var configuredMinimum=settings==null?null:settings.path(doubleMajor?"primaryDoubleMinimum":"primaryMinorMinimum");
        boolean thresholdKnown=!both && configuredMinimum!=null && configuredMinimum.isNumber();
        var policy=policies.findByDepartmentAndAdmissionYearAndMajorType(major.getDepartment(),student.getAdmissionYear(),MajorType.PRIMARY).orElse(null);
        var evaluated=policy==null?null:GraduationPolicyEvaluator.evaluate(policy,required.findAllActiveByGraduationRequirement(policy),history);
        var reasons=new ArrayList<String>();
        if(!thresholdKnown)reasons.add("다중전공 이수 시 이 학과의 주전공 최소학점은 자료 확인이 필요합니다.");
        if(evaluated==null)reasons.add("적용 가능한 주전공 상세 기준이 없거나 관리자가 기준을 변경했습니다.");
        var raw=policy==null?null:evaluated==null?GraduationProgressCalculator.calculate(policy,history,links):evaluated.credits(policy,history,links);
        var dept=thresholdKnown && raw!=null?credit(configuredMinimum.asInt(),raw.department().completed()):null;
        boolean met=dept!=null && dept.met() && raw.general().met() && raw.foundation().met() && evaluated!=null && evaluated.response().met();
        if(evaluated!=null && !evaluated.response().met())reasons.addAll(evaluated.response().reviewReasons());
        return result(student,major,reasons.isEmpty()?"APPLICABLE":evaluated==null?"POLICY_UNAVAILABLE":"REVIEW_REQUIRED",dept,raw==null?null:raw.general(),raw==null?null:raw.foundation(),evaluated==null?List.of():evaluated.response().requirements(),evaluated==null?null:evaluated.response(),policy==null?null:CoreGeneralProgressCalculator.calculate(policy,history),reasons,met && reasons.isEmpty());
    }

    private MultiMajorProgressResponse.Major secondary(Student student,StudentMajor major,List<StudentGrade> passed,List<CurriculumCourse> links){
        String dept=major.getDepartment().getName();boolean minor=major.getMajorType()==MajorType.MINOR;
        var reasons=new ArrayList<String>();String status="APPLICABLE";List<String> codes=List.of();
        Integer minimum=null;
        var settings=settings(dept,student.getAdmissionYear());
        if(settings!=null){
            var configuredMinimum=settings.path(minor?"minorMinimum":"doubleMinimum");
            if(configuredMinimum.isNumber())minimum=configuredMinimum.asInt();
            if(settings.path("requiresAdmission").asBoolean() && major.getAdmissionYear()==null){
                status="ADMISSION_REQUIRED";
                reasons.add("복수·부전공 합격 연도와 학기를 전공 정보에서 입력해 주세요. 입학연도로 교과과정을 대신 선택하지 않습니다.");
            }else{
                int basisYear=settings.path("requiresAdmission").asBoolean()?major.getAdmissionYear():student.getAdmissionYear();
                JsonNode selected=null;
                for(var period:settings.path("periods"))if(basisYear>=period.path("from").asInt() && basisYear<=period.path("through").asInt())selected=period;
                if(selected!=null){
                    var requiredCodes=new ArrayList<String>();
                    for(var code:selected.path(minor?"minorRequired":"doubleRequired"))requiredCodes.add(code.asText());
                    codes=List.copyOf(requiredCodes);
                    if(!minor && selected.path("doubleReviewReason").isTextual()){
                        status="REVIEW_REQUIRED";reasons.add(selected.path("doubleReviewReason").asText());
                    }
                }else status="POLICY_UNAVAILABLE";
            }
        }else status="POLICY_UNAVAILABLE";
        if(status.equals("POLICY_UNAVAILABLE")) reasons.add("이 학과·입학연도의 복수·부전공 필수·선수과목과 세부 기준은 문서 확인이 필요합니다. 다른 학과 기준으로 대체하지 않습니다.");
        var rows=new ArrayList<GraduationPolicyProgressResponse.Requirement>();
        for(String code:codes)rows.add(condition(dept,code,major.getAdmissionYear()==null?student.getAdmissionYear():major.getAdmissionYear(),passed));
        var ids=recognizedIds(major,passed,links);
        var completed=GradeSummaryCalculator.calculate(passed.stream().filter(g->ids.contains(g.getCourse().getEntityId())).toList()).completedCredits();
        var progress=minimum==null?null:credit(minimum,completed);
        return result(student,major,status,progress,null,null,rows,null,null,reasons,status.equals("APPLICABLE") && progress!=null && progress.met() && rows.stream().allMatch(GraduationPolicyProgressResponse.Requirement::completed));
    }

    private static Set<UUID> recognizedIds(StudentMajor major,List<StudentGrade> passed,List<CurriculumCourse> links){
        var annual=links.stream().filter(l->l.getCurriculum().isPublished() && l.getCurriculum().getDepartment().getDeletedAt()==null && l.getCurriculum().getDepartment().getEntityId().equals(major.getDepartment().getEntityId()))
            .filter(l->l.getDivision()==CurriculumDivision.MAJOR_REQUIRED || l.getDivision()==CurriculumDivision.MAJOR_ELECTIVE)
            .map(l->l.getCurriculum().getCurriculumYear()+":"+l.getCourse().getEntityId()).collect(Collectors.toSet());
        return passed.stream().filter(g->g.getCourse().getCategory()==CourseCategory.MAJOR && annual.contains(g.getAcademicYear()+":"+g.getCourse().getEntityId())).map(g->g.getCourse().getEntityId()).collect(Collectors.toCollection(HashSet::new));
    }

    private static GraduationPolicyProgressResponse.Requirement condition(String dept,String code,int policyYear,List<StudentGrade> passed){
        JsonNode rule=null;
        int sourceYear=policyYear>=2025?Math.min(policyYear,2026):2024;
        for(var p:SOURCE.path("policies"))if(p.path("department").asText().equals(dept)&&p.path("admissionYear").asInt()==sourceYear)
            for(var r:p.path("requirements"))if(r.path("code").asText().equals(code))rule=r;
        var candidates=new LinkedHashMap<String,Integer>();String name=code;
        if(rule!=null){name=rule.path("name").asText();for(var c:rule.path("accepted"))candidates.put(c.path("code").asText(),c.path("fromYear").asInt());}
        else{
            candidates.put(code,0);
            // Published 2021-2024 software prerequisite list also includes these former general subjects.
            if(code.equals("ACE1312")){name="이산수학";candidates.put("ITC1912",2025);}
            if(code.equals("ACE2105")){name="선형대수";candidates.put("ITC2905",2025);}
        }
        var best=passed.stream().filter(g->candidates.containsKey(g.getCourse().getCode()) && g.getAcademicYear()>=candidates.get(g.getCourse().getCode()))
            .sorted(Comparator.comparing(StudentGrade::getCredit).reversed().thenComparing(g->g.getCourse().getCode())).findFirst().orElse(null);
        var value=best==null?BigDecimal.ZERO:best.getCredit();
        return new GraduationPolicyProgressResponse.Requirement(code,name,"MAJOR",List.copyOf(candidates.keySet()),best==null?null:best.getCourse().getCode(),value.setScale(1),value.compareTo(new BigDecimal("3"))>=0,false);
    }

    private static MultiMajorProgressResponse.Major result(Student student,StudentMajor major,String status,CreditProgressResponse dept,CreditProgressResponse general,CreditProgressResponse foundation,List<GraduationPolicyProgressResponse.Requirement> rows,GraduationPolicyProgressResponse evaluation,CoreGeneralProgressResponse core,List<String> reasons,boolean met){
        return new MultiMajorProgressResponse.Major(major.getMajorType().name(),new DepartmentResponse(major.getDepartment().getEntityId(),major.getDepartment().getName()),student.getAdmissionYear(),major.getAdmissionYear(),major.getAdmissionTerm()==null?null:major.getAdmissionTerm().name(),status,dept,general,foundation,List.copyOf(rows),evaluation,core,List.copyOf(reasons),met);
    }
    private static CreditProgressResponse credit(int minimum,BigDecimal completed){var min=BigDecimal.valueOf(minimum).setScale(1);return new CreditProgressResponse(min,completed.setScale(1),min.subtract(completed).max(BigDecimal.ZERO),completed.compareTo(min)>=0);}
    private static JsonNode settings(String department,int entryYear){
        for(var policy:MULTI_RULES.path("policies"))if(policy.path("department").asText().equals(department) && entryYear>=policy.path("entryFrom").asInt() && entryYear<=policy.path("entryThrough").asInt())return policy;
        return null;
    }
    private static JsonNode loadRules(String file){try(var stream=MultiMajorProgressService.class.getResourceAsStream("/academic-rules/"+file)){return new ObjectMapper().readTree(stream);}catch(java.io.IOException e){throw new IllegalStateException(e);}}
}
