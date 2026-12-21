package ermiao.travelserver.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 数据看板中的热门城市（按行程生成量排序）。
 */
@Schema(description = "热门城市统计")
@Data
public class HotCityResponse {

    @Schema(description = "城市名称")
    private String city;

    @Schema(description = "行程生成次数")
    private Long planCount;
}
