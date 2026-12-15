package ermiao.travelserver.controller;

import ermiao.travelserver.common.Result;
import ermiao.travelserver.response.CityResponse;
import ermiao.travelserver.service.CityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "城市", description = "城市基础数据查询")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/cities")
@RequiredArgsConstructor
public class CityController {

    private final CityService cityService;

    @Operation(summary = "城市列表", description = "返回所有启用中的城市，结果使用 Redis 缓存")
    @GetMapping
    public Result<List<CityResponse>> list() {
        return Result.ok(cityService.listCities());
    }

    @Operation(summary = "热门城市", description = "返回启用中且标记为热门的城市，结果使用 Redis 缓存")
    @GetMapping("/hot")
    public Result<List<CityResponse>> hot() {
        return Result.ok(cityService.listHotCities());
    }
}
