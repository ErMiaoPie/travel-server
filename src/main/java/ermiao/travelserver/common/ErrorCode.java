package ermiao.travelserver.common;

import lombok.Getter;

/**
 * 业务错误码。code 同时用作 HTTP 状态码，message 为可直接返回给客户端的脱敏文案。
 */
@Getter
public enum ErrorCode {

    PARAM_ERROR(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或登录已过期"),
    LOGIN_FAILED(401, "用户名或密码错误"),
    FORBIDDEN(403, "无权访问"),
    ACCOUNT_DISABLED(403, "账号已被禁用"),
    PLAN_NOT_FOUND(404, "行程不存在"),
    SESSION_NOT_FOUND(404, "会话不存在"),
    CITY_NOT_FOUND(404, "城市不存在"),
    USER_NOT_FOUND(404, "用户不存在"),
    FOOTPRINT_NOT_FOUND(404, "尚未打卡该城市"),
    USERNAME_EXISTS(409, "用户名已被占用"),
    CITY_NAME_EXISTS(409, "城市名称已存在"),
    TOO_MANY_REQUESTS(429, "请求过于频繁，请稍后重试"),
    QUOTA_EXCEEDED(429, "今日 AI 使用次数已达上限，请明天再试"),
    INPUT_TOO_LONG(400, "输入内容过长"),
    LLM_SCENE_NOT_ALLOWED(403, "该 AI 功能暂未开放"),
    ADMIN_SELF_OPERATION(400, "不能对当前登录管理员执行该操作"),
    LAST_ADMIN_PROTECTED(400, "系统至少需要保留一个启用中的管理员"),
    INTERNAL_ERROR(500, "服务器内部错误"),
    LLM_CALL_FAILED(502, "AI 服务暂时不可用，请稍后重试"),
    LLM_RESPONSE_INVALID(502, "AI 返回内容格式异常，请稍后重试"),
    SERVICE_BUSY(503, "当前请求过多，请稍后重试");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
