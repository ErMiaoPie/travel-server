package ermiao.travelserver.common;

/**
 * 用户状态。DISABLED 用户不能登录，已签发的 token 在过期前仍可解析，
 * 访问用户相关接口时会再次校验状态。
 */
public enum UserStatus {
    ACTIVE,
    DISABLED
}
