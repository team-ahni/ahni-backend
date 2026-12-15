package com.ahni.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "복수·부전공이 있는 학생의 문서 기준 조회. 학과별 미확정 규칙은 확인 필요로 남기며 정책 행을 생성하지 않습니다.")
public record MultiMajorProgressResponse(
    @Schema(description = "복수 또는 부전공이 등록되어 있는지") boolean applicable,
    @Schema(description = "학생 전체 총학점. 여러 전공의 합계를 다시 더하지 않습니다.") CreditProgressResponse total,
    @Schema(description = "주전공·복수전공·부전공별 결과") List<Major> majors,
    @Schema(description = "전공 간 중복 인정 규칙이 필요한 실제 이수 과목 코드") List<String> overlapCourseCodes,
    @Schema(description = "전체 확인 사유") List<String> reviewReasons,
    @Schema(description = "모든 확인된 조건과 학점을 충족하고 확인 보류 사유가 없는지. 학교 최종 졸업 인증이 아님") boolean requirementsMet
) {
    public record Major(
        String majorType,
        DepartmentResponse department,
        @Schema(description = "입학연도") int entryYear,
        @Schema(description = "다중전공 합격 연도. 미입력 null") Integer admissionYear,
        @Schema(description = "다중전공 합격 학기. 미입력 null") String admissionTerm,
        @Schema(description = "APPLICABLE, ADMISSION_REQUIRED, POLICY_UNAVAILABLE, REVIEW_REQUIRED 중 하나") String status,
        @Schema(types = {"object", "null"}, description = "문서에서 확인된 전공 학점. 기준 미확인 시 null") CreditProgressResponse departmentCredits,
        @Schema(types = {"object", "null"}, description = "주전공 교양 학점") CreditProgressResponse generalCredits,
        @Schema(types = {"object", "null"}, description = "주전공 별도 전공기초 학점") CreditProgressResponse foundationCredits,
        @Schema(description = "학과·합격시점별 필수·선수과목. 대체 코드들은 한 항목 안에서 택1") List<GraduationPolicyProgressResponse.Requirement> prerequisites,
        @Schema(types = {"object", "null"}, description = "주전공 세부 교양 판정") GraduationPolicyProgressResponse policyEvaluation,
        @Schema(types = {"object", "null"}, description = "주전공 핵심교양 판정") CoreGeneralProgressResponse coreGeneral,
        @Schema(description = "이 전공의 확인 사유") List<String> reviewReasons,
        @Schema(description = "이 전공의 확인된 조건 충족") boolean met
    ) { }
}
