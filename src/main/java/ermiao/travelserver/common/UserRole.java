package ermiao.travelserver.common;

/**
 * 用户角色。数据库存字符串，Spring Security 中映射为 ROLE_ 前缀的权限。
 */
public enum UserRole {
    USER,
    ADMIN
}
