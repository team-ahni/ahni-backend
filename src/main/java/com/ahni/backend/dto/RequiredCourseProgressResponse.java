package com.ahni.backend.dto;
import com.ahni.backend.domain.RequiredCourseCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
public record RequiredCourseProgressResponse(
    @Schema(description = "필수과목 배정 식별자") UUID entityId,
    @Schema(description = "필수과목 분류") RequiredCourseCategory category,
    @Schema(description = "필수과목 정보") CourseResponse course,
    @Schema(description = "직접 이수·대체 인정 또는 문서상 필수 제외로 요건을 충족했는지", example = "true") boolean completed,
    @Schema(description = "문서에 명시된 필수 제외 여부. 이수 성적을 생성하지 않습니다.") boolean waived,
    @Schema(types = {"string", "null"}, description = "요건 충족에 사용한 실제 과목 코드. 지원된 정책에만 제공") String matchedCourseCode
) {
    public RequiredCourseProgressResponse(UUID entityId, RequiredCourseCategory category, CourseResponse course, boolean completed) {
        this(entityId, category, course, completed, false, null);
    }
}
