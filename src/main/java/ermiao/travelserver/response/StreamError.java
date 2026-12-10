package ermiao.travelserver.response;

import lombok.Data;

@Data
public class StreamError {
    private String type = "error";
    /** 脱敏后的错误提示，可直接展示给用户。 */
    private String error;
    /** 便于用户反馈问题时与服务端日志关联。 */
    private String traceId;

    public StreamError of(String error) {
        this.error = error;
        return this;
    }

    public StreamError of(String error, String traceId) {
        this.error = error;
        this.traceId = traceId;
        return this;
    }
}
