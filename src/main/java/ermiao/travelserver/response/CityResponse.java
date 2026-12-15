package ermiao.travelserver.response;

import ermiao.travelserver.entity.City;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 城市列表项。
 */
@Schema(description = "城市信息")
@Data
public class CityResponse {

    @Schema(description = "城市 ID")
    private Long id;

    @Schema(description = "城市名称")
    private String name;

    @Schema(description = "所属省份")
    private String province;

    @Schema(description = "封面图 URL")
    private String coverUrl;

    @Schema(description = "是否热门城市")
    private Boolean hot;

    @Schema(description = "城市简介")
    private String description;

    public static CityResponse from(City city) {
        CityResponse response = new CityResponse();
        response.setId(city.getId());
        response.setName(city.getName());
        response.setProvince(city.getProvince());
        response.setCoverUrl(city.getCoverUrl());
        response.setHot(Integer.valueOf(1).equals(city.getHot()));
        response.setDescription(city.getDescription());
        return response;
    }
}
