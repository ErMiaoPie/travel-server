package ermiao.travelserver.controller;

import ermiao.travelserver.common.Result;
import ermiao.travelserver.request.TravelRequest;
import ermiao.travelserver.response.TravelPlanDetailResponse;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.service.TravelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "旅行规划", description = "AI 行程生成")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/travel")
@RequiredArgsConstructor
public class RecommendController {

    private final TravelService travelService;

    @Operation(summary = "生成旅行规划",
            description = "根据城市、天数、预算调用 LLM 生成结构化行程，落库后返回含 planId 的行程详情")
    @PostMapping("/recommend")
    public Result<TravelPlanDetailResponse> recommend(@AuthenticationPrincipal LoginUser loginUser,
                                                      @Valid @RequestBody TravelRequest request) {
        return Result.ok(travelService.recommend(
                LoginUser.require(loginUser).id(),
                request.getCity(),
                request.getDays(),
                request.getBudget()));
    }
}
