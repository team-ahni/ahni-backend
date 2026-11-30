package com.ahni.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "핵심교양 A 또는 B 중 하나를 충족하면 met=true. 두 방식의 부분 실적을 합산하지 않습니다.")
public record CoreGeneralProgressResponse(
    @Schema(description = "핵심교양 충족 여부") boolean met,
    @Schema(description = "A: 지정 6과목 중 서로 다른 4과목·12학점") Designated designated,
    @Schema(description = "B: 허용 GED 영역 중 서로 다른 4영역에서 각 1과목·12학점") Areas areas
) {
    public record Designated(
        @Schema(description = "필요한 과목 수", example = "4") int requiredCourseCount,
        @Schema(description = "이수한 서로 다른 지정 과목 수") int completedCourseCount,
        @Schema(description = "서로 다른 지정 과목 중 학점이 높은 최대 4과목의 취득 학점") CreditProgressResponse credits,
        @Schema(description = "과목 수와 학점 모두 충족") boolean met
    ) { }
    public record Areas(
        @Schema(description = "허용 GED 영역 번호. 소융 24학번부터는 2·3·5·6", example = "[2,3,5,6]") List<Integer> allowedAreas,
        @Schema(description = "이수한 허용 GED 영역 번호. 오름차순, 중복 없음") List<Integer> completedAreas,
        @Schema(description = "필요한 서로 다른 영역 수", example = "4") int requiredAreaCount,
        @Schema(description = "영역마다 학점이 높은 1과목을 고른 뒤 최대 4영역의 취득 학점") CreditProgressResponse credits,
        @Schema(description = "영역 수와 학점 모두 충족") boolean met
    ) { }
}
