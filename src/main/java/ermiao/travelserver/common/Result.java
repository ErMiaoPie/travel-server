package ermiao.travelserver.common;

import lombok.Data;
import org.slf4j.MDC;

import java.time.OffsetDateTime;

/**
 * 统一响应包装。
 * <p>
 * traceId / timestamp 在工厂方法中统一填充，避免每个 Controller 重复设置。
 */
@Data
public class Result<T> {
    private Integer code;
    private String message;
    private T data;
    private String traceId;
    private String timestamp;

    public static <T> Result<T> ok() {
        return build(200, "成功");
    }

    public static <T> Result<T> ok(T data) {
        Result<T> result = Result.ok();
        result.setData(data);
        return result;
    }

    public static <T> Result<T> fail(Integer code, String message) {
        return build(code, message);
    }

    private static <T> Result<T> build(int code, String message) {
        Result<T> result = new Result<>();
        result.setCode(code);
        result.setMessage(message);
        result.setTraceId(MDC.get(TraceConstants.TRACE_ID));
        result.setTimestamp(OffsetDateTime.now().toString());
        return result;
    }
}
