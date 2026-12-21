package ermiao.travelserver.response;

import ermiao.travelserver.entity.City;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端城市信息：相比用户端 CityResponse 额外包含状态与时间字段。
 */
@Schema(description = "管理端城市信息")
@Data
public class AdminCityResponse {

    private Long id;
    private String name;
    private String province;
    private String coverUrl;
    private Boolean hot;
    private String description;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static AdminCityResponse from(City city) {
        AdminCityResponse response = new AdminCityResponse();
        response.setId(city.getId());
        response.setName(city.getName());
        response.setProvince(city.getProvince());
        response.setCoverUrl(city.getCoverUrl());
        response.setHot(Integer.valueOf(1).equals(city.getHot()));
        response.setDescription(city.getDescription());
        response.setStatus(city.getStatus());
        response.setCreatedAt(city.getCreatedAt());
        response.setUpdatedAt(city.getUpdatedAt());
        return response;
    }
}
