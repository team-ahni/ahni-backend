package com.ahni.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import com.ahni.backend.domain.AcademicTerm;

import java.util.UUID;

public record StudentMajorUpdateRequest(
    @NotNull
    @Schema(description = "주전공 학과 식별자")
    UUID primaryDepartmentEntityId,

    @Schema(description = "복수전공 학과 식별자", nullable = true)
    UUID doubleMajorDepartmentEntityId,

    @Schema(description = "부전공 학과 식별자", nullable = true)
    UUID minorDepartmentEntityId,
    @Schema(description = "복수전공 합격 연도. 학번과 별개이며 합격 학기와 함께 입력. 생략 시 같은 전공의 기존 값을 보존") Integer doubleMajorAdmissionYear,
    @Schema(description = "복수전공 합격 정규 학기") AcademicTerm doubleMajorAdmissionTerm,
    @Schema(description = "부전공 합격 연도. 합격 학기와 함께 입력. 생략 시 같은 전공의 기존 값을 보존") Integer minorAdmissionYear,
    @Schema(description = "부전공 합격 정규 학기") AcademicTerm minorAdmissionTerm,
    @Schema(description = "부여된 복수전공 합격 시점을 명시적으로 비우는지. 합격 연도·학기와 동시에 보낼 수 없음") Boolean clearDoubleMajorAdmission,
    @Schema(description = "부여된 부전공 합격 시점을 명시적으로 비우는지") Boolean clearMinorAdmission
) {
    public StudentMajorUpdateRequest(UUID primaryDepartmentEntityId, UUID doubleMajorDepartmentEntityId, UUID minorDepartmentEntityId,
        Integer doubleMajorAdmissionYear, AcademicTerm doubleMajorAdmissionTerm, Integer minorAdmissionYear, AcademicTerm minorAdmissionTerm) {
        this(primaryDepartmentEntityId, doubleMajorDepartmentEntityId, minorDepartmentEntityId, doubleMajorAdmissionYear, doubleMajorAdmissionTerm, minorAdmissionYear, minorAdmissionTerm, null, null);
    }
    public StudentMajorUpdateRequest(UUID primaryDepartmentEntityId, UUID doubleMajorDepartmentEntityId, UUID minorDepartmentEntityId) {
        this(primaryDepartmentEntityId, doubleMajorDepartmentEntityId, minorDepartmentEntityId, null, null, null, null);
    }
}
