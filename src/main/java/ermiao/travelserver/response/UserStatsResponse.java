package ermiao.travelserver.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 个人中心统计数据。
 */
@Schema(description = "个人统计")
@Data
public class UserStatsResponse {

    @Schema(description = "足迹城市数")
    private long footprintCount;

    @Schema(description = "生成行程数（不含已删除）")
    private long planCount;

    @Schema(description = "等级（由足迹和行程数计算）")
    private int level;

    @Schema(description = "等级称号")
    private String levelTitle;
}
