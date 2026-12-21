package ermiao.travelserver.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理端新增 / 修改城市请求。修改时未传的可选字段保持原值。
 */
@Schema(description = "城市新增/修改请求")
@Data
public class CitySaveRequest {

    @Schema(description = "城市名称", example = "苏州")
    @NotBlank(message = "城市名称不能为空")
    @Size(max = 50, message = "城市名称长度不能超过 50 个字符")
    private String name;

    @Schema(description = "所属省份", example = "江苏省")
    @Size(max = 50, message = "省份长度不能超过 50 个字符")
    private String province;

    @Schema(description = "封面图 URL", example = "https://example.com/city.png")
    @Size(max = 500, message = "封面图 URL 不能超过 500 个字符")
    private String coverUrl;

    @Schema(description = "是否热门城市", example = "false")
    private Boolean hot;

    @Schema(description = "城市简介", example = "园林与水乡之城")
    @Size(max = 500, message = "城市简介不能超过 500 个字符")
    private String description;

    @Schema(description = "状态：ACTIVE 启用 / DISABLED 停用", example = "ACTIVE")
    @Pattern(regexp = "ACTIVE|DISABLED", message = "状态仅支持 ACTIVE 或 DISABLED")
    private String status;
}
