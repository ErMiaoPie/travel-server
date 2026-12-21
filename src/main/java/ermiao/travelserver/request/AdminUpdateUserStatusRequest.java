package ermiao.travelserver.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Schema(description = "管理端修改用户状态请求")
@Data
public class AdminUpdateUserStatusRequest {

    @Schema(description = "目标状态：ACTIVE 启用 / DISABLED 禁用", example = "DISABLED")
    @NotBlank(message = "状态不能为空")
    @Pattern(regexp = "ACTIVE|DISABLED", message = "状态仅支持 ACTIVE 或 DISABLED")
    private String status;
}
