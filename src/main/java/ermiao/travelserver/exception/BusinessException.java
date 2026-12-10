package ermiao.travelserver.exception;

import ermiao.travelserver.common.ErrorCode;
import lombok.Getter;

/**
 * 业务异常：携带 {@link ErrorCode}，由 GlobalExceptionHandler 统一转换为对应 HTTP 状态码。
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public BusinessException(ErrorCode errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
    }
}
