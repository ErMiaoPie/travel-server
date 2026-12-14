package ermiao.travelserver.controller;

import ermiao.travelserver.common.Result;
import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.response.TravelPlanDetailResponse;
import ermiao.travelserver.response.TravelPlanSummaryResponse;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.service.TravelPlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "我的行程", description = "行程分页、详情、删除")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/travel/plans")
@RequiredArgsConstructor
public class TravelPlanController {

    private final TravelPlanService travelPlanService;

    @Operation(summary = "分页查询我的行程", description = "page 从 1 开始，size 最大 50")
    @GetMapping
    public Result<PageResponse<TravelPlanSummaryResponse>> page(
            @AuthenticationPrincipal LoginUser loginUser,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size) {
        return Result.ok(travelPlanService.pageByUser(LoginUser.require(loginUser).id(), page, size));
    }

    @Operation(summary = "行程详情", description = "只能查看自己的行程，不存在或非本人所有均返回 404")
    @GetMapping("/{id}")
    public Result<TravelPlanDetailResponse> detail(@AuthenticationPrincipal LoginUser loginUser,
                                                   @PathVariable Long id) {
        return Result.ok(travelPlanService.getOwned(LoginUser.require(loginUser).id(), id));
    }

    @Operation(summary = "删除行程", description = "逻辑删除，只能删除自己的行程")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@AuthenticationPrincipal LoginUser loginUser,
                               @PathVariable Long id) {
        travelPlanService.deleteOwned(LoginUser.require(loginUser).id(), id);
        return Result.ok();
    }
}
