package ermiao.travelserver.response;

import ermiao.travelserver.entity.City;
import ermiao.travelserver.entity.UserFootprint;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 足迹打卡记录（附带城市基础信息，前端可直接展示）。
 */
@Schema(description = "足迹打卡记录")
@Data
public class FootprintResponse {

    @Schema(description = "足迹记录 ID")
    private Long id;

    @Schema(description = "城市 ID")
    private Long cityId;

    @Schema(description = "城市名称")
    private String cityName;

    @Schema(description = "所属省份")
    private String province;

    @Schema(description = "打卡时间")
    private LocalDateTime visitedAt;

    public static FootprintResponse from(UserFootprint footprint, City city) {
        FootprintResponse response = new FootprintResponse();
        response.setId(footprint.getId());
        response.setCityId(footprint.getCityId());
        response.setCityName(city.getName());
        response.setProvince(city.getProvince());
        response.setVisitedAt(footprint.getVisitedAt());
        return response;
    }
}
