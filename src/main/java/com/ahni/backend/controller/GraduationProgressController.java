package com.ahni.backend.controller;

import com.ahni.backend.dto.ApiErrorResponse;
import com.ahni.backend.dto.GraduationProgressResponse;
import com.ahni.backend.service.GraduationProgressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/graduation-progress")
public class GraduationProgressController {
    private final GraduationProgressService graduationProgressService;

    public GraduationProgressController(
        GraduationProgressService graduationProgressService
    ) {
        this.graduationProgressService = graduationProgressService;
    }

    @Operation(
        summary = "내 졸업요건 학점 충족도 조회",
        description = "[인증 O] 학과·입학년도·전공유형별 졸업요건을 선택합니다. 전공 학점은 해당 학과의 공개 교과과정과 성적 수강연도·과목이 일치할 때 인정합니다. 총학점은 중복 합산하지 않습니다. 대체된 성적과 F/NP는 이수로 인정하지 않으며 P/RPL은 인정합니다. 승인된 주전공 HWP 정책은 핵심교양 지정 6과목 중 4과목 또는 GED 서로 다른 4영역(소융 24학번부터 2·3·5·6)을 각각 12학점으로 판정합니다. 두 방법의 실적은 합산하지 않습니다. policyEvaluation은 검토된 주전공의 영어·대체 이수·중점/기초/계열/핵심교양 판정을 제공합니다. 메카 24학번 교양은 사용자 확정한 40학점을 적용합니다. 모든 조건과 학점을 충족하면 입력 당시의 기준 evaluationComplete 값과 별개로 진행률의 evaluationComplete 및 requirementsMet가 true가 됩니다. 미충족 항목을 개인 이력 없이 자동 면제하지 않습니다. 지원되지 않거나 관리자가 변경한 정책은 기존 보류를 유지합니다. 전공별 안내이며 학교의 복수전공 중복 인정이나 최종 졸업 판정은 아닙니다.",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "졸업요건 학점 충족도 조회 성공",
            content = @Content(
                mediaType = "application/json",
                array = @ArraySchema(
                    schema = @Schema(implementation = GraduationProgressResponse.class)
                ),
                examples = @ExampleObject(value = """
                    [
                      {
                        "requirementEntityId": "00000000-0000-0000-0000-000000000401",
                        "admissionYear": 2024,
                        "majorType": "PRIMARY",
                        "department": {
                          "entityId": "00000000-0000-0000-0000-000000000001",
                          "name": "소프트웨어융합공학과"
                        },
                        "credits": {
                          "total": {
                            "required": 130.0,
                            "completed": 42.0,
                            "remaining": 88.0,
                            "met": false
                          },
                          "department": {
                            "required": 60.0,
                            "completed": 24.0,
                            "remaining": 36.0,
                            "met": false
                          },
                          "general": {
                            "required": 30.0,
                            "completed": 12.0,
                            "remaining": 18.0,
                            "met": false
                          }
                        },
                        "requiredCourses": [],
                        "requirementsMet": false,
                        "evaluationComplete": false,
                        "policyEvaluation": null,
                        "coreGeneral": {
                          "met": false,
                          "designated": {
                            "requiredCourseCount": 4, "completedCourseCount": 0,
                            "credits": {"required": 12.0, "completed": 0.0, "remaining": 12.0, "met": false},
                            "met": false
                          },
                          "areas": {
                            "allowedAreas": [2, 3, 5, 6], "completedAreas": [], "requiredAreaCount": 4,
                            "credits": {"required": 12.0, "completed": 0.0, "remaining": 12.0, "met": false},
                            "met": false
                          }
                        }
                      }
                    ]
                    """)
            )
        ),
        @ApiResponse(responseCode = "401", description = "인증 실패", content = @Content),
        @ApiResponse(
            responseCode = "404",
            description = "학생 프로필 또는 적용 가능한 졸업요건을 찾을 수 없음",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ApiErrorResponse.class),
                examples = {
                    @ExampleObject(name = "학생 없음", value = """
                        {"code":"STUDENT_NOT_FOUND","message":"학생 프로필을 찾을 수 없습니다."}
                        """),
                    @ExampleObject(name = "졸업요건 없음", value = """
                        {"code":"GRADUATION_REQUIREMENT_NOT_FOUND","message":"학생의 입학연도와 전공에 맞는 졸업요건을 찾을 수 없습니다."}
                        """)
                }
            )
        )
    })
    @GetMapping
    public List<GraduationProgressResponse> getProgress(
        @AuthenticationPrincipal Jwt jwt
    ) {
        return graduationProgressService.getProgress(
            UUID.fromString(jwt.getSubject())
        );
    }
}
