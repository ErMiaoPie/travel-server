package ermiao.travelserver.controller;

import ermiao.travelserver.common.Result;
import ermiao.travelserver.request.FootprintRequest;
import ermiao.travelserver.response.FootprintResponse;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.service.FootprintService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "足迹打卡", description = "个人足迹查询与打卡")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/users/me/footprints")
@RequiredArgsConstructor
public class FootprintController {

    private final FootprintService footprintService;

    @Operation(summary = "我的足迹列表", description = "按打卡时间倒序返回当前用户去过的城市")
    @GetMapping
    public Result<List<FootprintResponse>> list(@AuthenticationPrincipal LoginUser loginUser) {
        return Result.ok(footprintService.listFootprints(LoginUser.require(loginUser).id()));
    }

    @Operation(summary = "城市足迹打卡", description = "同一城市重复打卡幂等，返回该城市的足迹记录")
    @PostMapping
    public Result<FootprintResponse> checkIn(@AuthenticationPrincipal LoginUser loginUser,
                                             @Valid @RequestBody FootprintRequest request) {
        return Result.ok(footprintService.checkIn(
                LoginUser.require(loginUser).id(),
                request.getCityId()));
    }

    @Operation(summary = "取消城市足迹", description = "删除当前用户在该城市的打卡记录")
    @DeleteMapping("/{cityId}")
    public Result<Void> remove(@AuthenticationPrincipal LoginUser loginUser,
                               @PathVariable Long cityId) {
        footprintService.remove(LoginUser.require(loginUser).id(), cityId);
        return Result.ok();
    }
}
