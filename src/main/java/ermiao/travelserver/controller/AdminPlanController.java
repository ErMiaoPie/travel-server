package ermiao.travelserver.controller;

import ermiao.travelserver.common.Result;
import ermiao.travelserver.response.AdminTravelPlanDetailResponse;
import ermiao.travelserver.response.AdminTravelPlanResponse;
import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.service.AdminPlanService;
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

@Tag(name = "管理端-行程", description = "全部用户行程的查询与删除（需 ADMIN）")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/admin/plans")
@RequiredArgsConstructor
public class AdminPlanController {

    private final AdminPlanService adminPlanService;

    @Operation(summary = "分页查询全部行程", description = "支持按城市/标题关键字、所属用户 ID 筛选；page 从 1 开始，size 最大 50")
    @GetMapping
    public Result<PageResponse<AdminTravelPlanResponse>> page(
            @AuthenticationPrincipal LoginUser loginUser,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long userId) {
        return Result.ok(adminPlanService.pagePlans(
                LoginUser.require(loginUser).id(), page, size, keyword, userId));
    }

    @Operation(summary = "行程详情", description = "可查看任意用户的行程详情")
    @GetMapping("/{id}")
    public Result<AdminTravelPlanDetailResponse> detail(@AuthenticationPrincipal LoginUser loginUser,
                                                        @PathVariable Long id) {
        return Result.ok(adminPlanService.getPlan(LoginUser.require(loginUser).id(), id));
    }

    @Operation(summary = "删除行程", description = "逻辑删除任意用户的行程")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@AuthenticationPrincipal LoginUser loginUser,
                               @PathVariable Long id) {
        adminPlanService.deletePlan(LoginUser.require(loginUser).id(), id);
        return Result.ok();
    }
}
