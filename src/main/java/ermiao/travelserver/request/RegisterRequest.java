package ermiao.travelserver.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "注册请求")
@Data
public class RegisterRequest {

    @Schema(description = "用户名（4-20 位字母、数字或下划线）", example = "traveler01")
    @NotBlank(message = "用户名不能为空")
    @Pattern(regexp = "^[A-Za-z0-9_]{4,20}$", message = "用户名需为 4-20 位字母、数字或下划线")
    private String username;

    @Schema(description = "密码（6-32 个字符）", example = "123456")
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需为 6-32 个字符")
    private String password;

    @Schema(description = "昵称，不填默认与用户名相同", example = "环游小野")
    @Size(max = 50, message = "昵称长度不能超过 50 个字符")
    private String nickname;
}
