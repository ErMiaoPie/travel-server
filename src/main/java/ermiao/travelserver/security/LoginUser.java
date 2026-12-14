package ermiao.travelserver.security;

/**
 * 写入 SecurityContext 的登录用户信息。
 * <p>
 * 直接来源于 JWT claims，因此每次请求无需查库；用户状态在业务接口中按需校验。
 */
public record LoginUser(Long id, String username, String role) {
}
