package com.ahni.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

@Schema(description = "검토된 HWP 기준의 영어·대체·면제·세부 교양 판정. 원 DB 기준을 변경하지 않는 조회 결과입니다.")
public record GraduationPolicyProgressResponse(
    @Schema(description = "적용 규칙 버전", example = "primary-2026-12-01") String version,
    @Schema(description = "개별 필수·영어·교양 분류·핵심교양 모두 충족. 전체 학점 기준은 별도") boolean met,
    @Schema(description = "중점·기초·계열·핵심 교양별 진행률") List<GeneralCategory> generalCategories,
    @Schema(description = "한 항목 안의 acceptedCodes는 택1. 항목 간에는 모두 충족해야 합니다.") List<Requirement> requirements,
    @Schema(description = "자동 면제하지 않는 개인 학적 이력 확인 사유") List<String> reviewReasons
) {
    public record GeneralCategory(
        @Schema(description = "FOCUS, BASIC, TRACK, CORE 중 하나") String category,
        @Schema(description = "요구 학점") BigDecimal required,
        @Schema(description = "인정 학점. 같은 논리적 필수 항목의 대체 과목은 한 번만 셉니다.") BigDecimal completed,
        @Schema(description = "남은 학점") BigDecimal remaining,
        @Schema(description = "해당 분류 학점 및 모든 필수 항목 충족") boolean met
    ) { }
    public record Requirement(
        @Schema(description = "기준 과목 코드. 영어 선택은 ENGLISH") String code,
        @Schema(description = "기준 과목명") String name,
        @Schema(description = "MAJOR, FOUNDATION, FOCUS, BASIC, TRACK 중 하나") String group,
        @Schema(description = "해당 학과·학번에서 인정 가능한 코드. 실제 성적의 시행 연도도 확인합니다.") List<String> acceptedCodes,
        @Schema(types = {"string", "null"}, description = "유효 이수 성적에서 선택한 실제 코드") String matchedCode,
        @Schema(description = "선택한 한 과목의 취득학점. 면제 자체는 학점을 생성하지 않습니다.") BigDecimal completedCredit,
        @Schema(description = "과목 이수 또는 문서에 명시된 일괄 면제·필수 제외 충족") boolean completed,
        @Schema(description = "문서에 명시된 필수 제외. 개인 이력 기반 면제는 포함하지 않습니다.") boolean waived
    ) { }
}
