package com.ahni.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;
import java.util.List;

public record GraduationProgressResponse(
    @Schema(
        description = "졸업요건 식별자",
        example = "00000000-0000-0000-0000-000000000401"
    )
    UUID requirementEntityId,
    @Schema(description = "적용 입학연도", example = "2024")
    Integer admissionYear,
    @Schema(
        description = "적용 전공 유형",
        example = "PRIMARY",
        allowableValues = {"PRIMARY", "DOUBLE_MAJOR", "MINOR"}
    )
    String majorType,
    @Schema(description = "적용 학과")
    DepartmentResponse department,
    @Schema(description = "학점 충족도")
    GraduationCreditProgressResponse credits,
    @Schema(description = "필수과목별 이수 여부") List<RequiredCourseProgressResponse> requiredCourses,
    @Schema(description = "학점 및 필수과목 기준 충족 여부. 학교의 최종 졸업 판정이 아님", example = "false") boolean requirementsMet,
    @Schema(description = "이 학생 기록을 전체 충족으로 확정 가능한지. 검토된 주전공은 모든 학점·영어·교양·대체 조건을 충족하면 true, 개인 면제가 필요한 미충족 기록은 false입니다. 기준 조회의 입력 당시 표시와 다를 수 있습니다.") boolean evaluationComplete,
    @Schema(types = {"object", "null"}, description = "핵심교양 A/B 판정. 승인된 주전공 HWP 정책만 제공하며 기존·미지원 정책은 null입니다.")
    CoreGeneralProgressResponse coreGeneral,
    @Schema(types = {"object", "null"}, description = "검토된 주전공 기준의 영어·대체·세부 교양 판정. 미지원 또는 관리자 변경 정책은 null입니다.")
    GraduationPolicyProgressResponse policyEvaluation
) {
    public GraduationProgressResponse(UUID requirementEntityId, Integer admissionYear, String majorType,
        DepartmentResponse department, GraduationCreditProgressResponse credits,
        List<RequiredCourseProgressResponse> requiredCourses, boolean requirementsMet, boolean evaluationComplete,
        CoreGeneralProgressResponse coreGeneral) {
        this(requirementEntityId, admissionYear, majorType, department, credits, requiredCourses, requirementsMet, evaluationComplete, coreGeneral, null);
    }

    public GraduationProgressResponse(UUID requirementEntityId, Integer admissionYear, String majorType,
        DepartmentResponse department, GraduationCreditProgressResponse credits,
        List<RequiredCourseProgressResponse> requiredCourses, boolean requirementsMet, boolean evaluationComplete) {
        this(requirementEntityId, admissionYear, majorType, department, credits, requiredCourses, requirementsMet, evaluationComplete, null);
    }

    public GraduationProgressResponse(UUID requirementEntityId, Integer admissionYear, String majorType,
        DepartmentResponse department, GraduationCreditProgressResponse credits,
        List<RequiredCourseProgressResponse> requiredCourses, boolean requirementsMet) {
        this(requirementEntityId, admissionYear, majorType, department, credits, requiredCourses, requirementsMet, true, null);
    }
}
