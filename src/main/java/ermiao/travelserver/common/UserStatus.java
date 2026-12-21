package ermiao.travelserver.common;

/**
 * 用户状态。DISABLED 用户不能登录，JWT 过滤器也会在每次请求时校验状态，
 * 已签发的 token 在用户被禁用后立即失效。
 */
public enum UserStatus {
    ACTIVE,
    DISABLED
}
