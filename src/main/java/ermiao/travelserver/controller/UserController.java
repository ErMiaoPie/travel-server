package ermiao.travelserver.controller;

import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.Result;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.request.UpdateProfileRequest;
import ermiao.travelserver.response.UserInfoResponse;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "用户", description = "当前用户信息与个人资料")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "当前登录用户", description = "根据 JWT 中的用户 ID 查询用户信息")
    @GetMapping("/me")
    public Result<UserInfoResponse> me(@AuthenticationPrincipal LoginUser loginUser) {
        return Result.ok(userService.getCurrentUser(requireLoginUser(loginUser).id()));
    }

    @Operation(summary = "修改个人资料", description = "目前支持修改昵称与头像 URL，字段为 null 表示不修改")
    @PutMapping("/me")
    public Result<UserInfoResponse> updateProfile(@AuthenticationPrincipal LoginUser loginUser,
                                                  @Valid @RequestBody UpdateProfileRequest request) {
        return Result.ok(userService.updateProfile(requireLoginUser(loginUser).id(), request));
    }

    private LoginUser requireLoginUser(LoginUser loginUser) {
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return loginUser;
    }
}
