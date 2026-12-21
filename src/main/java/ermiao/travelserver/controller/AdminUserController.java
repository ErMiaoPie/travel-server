package ermiao.travelserver.controller;

import ermiao.travelserver.common.Result;
import ermiao.travelserver.request.AdminUpdateUserRoleRequest;
import ermiao.travelserver.request.AdminUpdateUserStatusRequest;
import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.response.UserInfoResponse;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.service.AdminUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "管理端-用户", description = "用户分页、启用/禁用、角色调整（需 ADMIN）")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    @Operation(summary = "分页查询用户", description = "支持按用户名/昵称关键字、角色、状态筛选；page 从 1 开始，size 最大 50")
    @GetMapping
    public Result<PageResponse<UserInfoResponse>> page(
            @AuthenticationPrincipal LoginUser loginUser,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status) {
        return Result.ok(adminUserService.pageUsers(
                LoginUser.require(loginUser).id(), page, size, keyword, role, status));
    }

    @Operation(summary = "启用/禁用用户", description = "禁用后该用户已签发的 token 立即失效；不能禁用当前登录管理员")
    @PutMapping("/{id}/status")
    public Result<UserInfoResponse> updateStatus(@AuthenticationPrincipal LoginUser loginUser,
                                                 @PathVariable Long id,
                                                 @Valid @RequestBody AdminUpdateUserStatusRequest request) {
        return Result.ok(adminUserService.updateUserStatus(
                LoginUser.require(loginUser).id(), id, request.getStatus()));
    }

    @Operation(summary = "调整用户角色", description = "USER / ADMIN；不能降级当前登录管理员")
    @PutMapping("/{id}/role")
    public Result<UserInfoResponse> updateRole(@AuthenticationPrincipal LoginUser loginUser,
                                               @PathVariable Long id,
                                               @Valid @RequestBody AdminUpdateUserRoleRequest request) {
        return Result.ok(adminUserService.updateUserRole(
                LoginUser.require(loginUser).id(), id, request.getRole()));
    }
}
