package com.ahni.backend.dto;

import com.ahni.backend.domain.AccountStatus;
import com.ahni.backend.domain.AcademicTerm;
import com.ahni.backend.domain.EnrollmentStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public record StudentProfileResponse(
    @Schema(description = "학생 외부 식별자", example = "00000000-0000-0000-0000-000000000020")
    UUID studentEntityId,

    @Schema(description = "인증된 학교 이메일", example = "student@inha.edu")
    String email,

    @Schema(description = "닉네임", example = "인하")
    String nickname,

    DepartmentResponse primaryDepartment,

    @Schema(description = "복수전공 학과", nullable = true)
    DepartmentResponse doubleMajorDepartment,

    @Schema(description = "부전공 학과", nullable = true)
    DepartmentResponse minorDepartment,

    @Schema(description = "입학연도", example = "2024")
    Integer admissionYear,

    @Schema(description = "재학 상태", example = "ENROLLED")
    EnrollmentStatus enrollmentStatus,

    @Schema(description = "계정 상태", example = "ACTIVE")
    AccountStatus accountStatus,
    @Schema(description = "복수전공 합격 연도. 미입력은 null") Integer doubleMajorAdmissionYear,
    @Schema(description = "복수전공 합격 학기") AcademicTerm doubleMajorAdmissionTerm,
    @Schema(description = "부전공 합격 연도. 미입력은 null") Integer minorAdmissionYear,
    @Schema(description = "부전공 합격 학기") AcademicTerm minorAdmissionTerm
) {
    public StudentProfileResponse(UUID studentEntityId, String email, String nickname, DepartmentResponse primaryDepartment,
        DepartmentResponse doubleMajorDepartment, DepartmentResponse minorDepartment, Integer admissionYear,
        EnrollmentStatus enrollmentStatus, AccountStatus accountStatus) {
        this(studentEntityId,email,nickname,primaryDepartment,doubleMajorDepartment,minorDepartment,admissionYear,enrollmentStatus,accountStatus,null,null,null,null);
    }
}
