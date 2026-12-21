package ermiao.travelserver.controller;

import ermiao.travelserver.common.Result;
import ermiao.travelserver.request.CitySaveRequest;
import ermiao.travelserver.response.AdminCityResponse;
import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.service.AdminCityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "管理端-城市", description = "城市增删改查（需 ADMIN），变更后自动清理城市缓存")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/admin/cities")
@RequiredArgsConstructor
public class AdminCityController {

    private final AdminCityService adminCityService;

    @Operation(summary = "分页查询城市", description = "包含停用城市；支持按名称/省份关键字、状态筛选；page 从 1 开始，size 最大 50")
    @GetMapping
    public Result<PageResponse<AdminCityResponse>> page(
            @AuthenticationPrincipal LoginUser loginUser,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status) {
        return Result.ok(adminCityService.pageCities(
                LoginUser.require(loginUser).id(), page, size, keyword, status));
    }

    @Operation(summary = "新增城市", description = "城市名称唯一；hot 默认 false，status 默认 ACTIVE")
    @PostMapping
    public Result<AdminCityResponse> create(@AuthenticationPrincipal LoginUser loginUser,
                                            @Valid @RequestBody CitySaveRequest request) {
        return Result.ok(adminCityService.createCity(LoginUser.require(loginUser).id(), request));
    }

    @Operation(summary = "修改城市", description = "未传的可选字段保持原值；修改后清理城市列表/热门城市缓存")
    @PutMapping("/{id}")
    public Result<AdminCityResponse> update(@AuthenticationPrincipal LoginUser loginUser,
                                            @PathVariable Long id,
                                            @Valid @RequestBody CitySaveRequest request) {
        return Result.ok(adminCityService.updateCity(LoginUser.require(loginUser).id(), id, request));
    }

    @Operation(summary = "删除城市", description = "逻辑删除；删除后清理城市列表/热门城市缓存")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@AuthenticationPrincipal LoginUser loginUser,
                               @PathVariable Long id) {
        adminCityService.deleteCity(LoginUser.require(loginUser).id(), id);
        return Result.ok();
    }
}
