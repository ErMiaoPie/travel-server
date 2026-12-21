package ermiao.travelserver.controller;

import ermiao.travelserver.common.Result;
import ermiao.travelserver.response.DashboardResponse;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.service.AdminDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "管理端-看板", description = "数据看板（需 ADMIN）")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final AdminDashboardService adminDashboardService;

    @Operation(summary = "数据看板",
            description = "返回用户数、今日生成行程数、热门城市 TOP5（按行程生成量）、LLM 调用次数/成功率与 token 消耗")
    @GetMapping
    public Result<DashboardResponse> dashboard(@AuthenticationPrincipal LoginUser loginUser) {
        return Result.ok(adminDashboardService.getDashboard(LoginUser.require(loginUser).id()));
    }
}
