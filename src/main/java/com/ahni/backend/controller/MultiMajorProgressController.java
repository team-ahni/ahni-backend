package com.ahni.backend.controller;

import com.ahni.backend.dto.*;
import com.ahni.backend.service.MultiMajorProgressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.*;
import io.swagger.v3.oas.annotations.responses.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/graduation-multi-progress")
public class MultiMajorProgressController {
    private final MultiMajorProgressService service;
    public MultiMajorProgressController(MultiMajorProgressService service){this.service=service;}
    @Operation(summary="내 복수·부전공 졸업 준비 현황",description="[인증 O] 본인의 활성 전공과 성적만 조회합니다. 필요 학점은 입학연도, 소융 선수과목은 다중전공 합격 연도·학기로 선택합니다. 합격 시점을 생성일로 추측하지 않습니다. 확인된 메카·소융·반도체 선수과목과 주전공 학점 완화만 적용하고 금융·산경의 미확인 목록, 동시 복수/부전공, 중복 인정, 개인 면제는 확인 필요로 남깁니다. 총학점은 실제 유효 성적을 한 번만 셉니다. 연도별 공개 전공 연결이 없는 성적은 전공학점으로 임의 인정하지 않습니다. 미등록 정책 때문에 다른 전공 현황을 숨기지 않습니다. 학교 최종 졸업 인증이 아닙니다.",security=@SecurityRequirement(name="bearerAuth"))
    @ApiResponses({
        @ApiResponse(responseCode="200",description="확인된 결과와 미확인 사유. 다중전공이 없으면 applicable=false",content=@Content(schema=@Schema(implementation=MultiMajorProgressResponse.class),examples=@ExampleObject(value="""
            {"applicable":false,"total":{"required":126.0,"completed":0.0,"remaining":126.0,"met":false},"majors":[],"overlapCourseCodes":[],"reviewReasons":[],"requirementsMet":false}
            """))),
        @ApiResponse(responseCode="401",description="인증 실패",content=@Content),
        @ApiResponse(responseCode="404",description="학생 없음",content=@Content(schema=@Schema(implementation=ApiErrorResponse.class),examples=@ExampleObject(value="""
            {"code":"STUDENT_NOT_FOUND","message":"학생 프로필을 찾을 수 없습니다."}
            """)))
    })
    @GetMapping public MultiMajorProgressResponse get(@AuthenticationPrincipal Jwt jwt){return service.getProgress(UUID.fromString(jwt.getSubject()));}
}
