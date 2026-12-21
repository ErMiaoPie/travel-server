package ermiao.travelserver.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Schema(description = "管理端修改用户角色请求")
@Data
public class AdminUpdateUserRoleRequest {

    @Schema(description = "目标角色：USER 普通用户 / ADMIN 管理员", example = "ADMIN")
    @NotBlank(message = "角色不能为空")
    @Pattern(regexp = "USER|ADMIN", message = "角色仅支持 USER 或 ADMIN")
    private String role;
}
