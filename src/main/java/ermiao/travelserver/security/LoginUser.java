package ermiao.travelserver.security;

import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.exception.BusinessException;

/**
 * 写入 SecurityContext 的登录用户信息。
 * <p>
 * 直接来源于 JWT claims，因此每次请求无需查库；用户状态在业务接口中按需校验。
 */
public record LoginUser(Long id, String username, String role) {

    /**
     * 正常情况下 SecurityConfig 已保证受保护接口一定有认证信息，这里只做兜底。
     */
    public static LoginUser require(LoginUser loginUser) {
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return loginUser;
    }
}
