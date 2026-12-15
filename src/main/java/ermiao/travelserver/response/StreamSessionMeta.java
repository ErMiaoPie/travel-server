package ermiao.travelserver.response;

import lombok.Data;

/**
 * 流式对话开始事件：告诉客户端本次对话所属的会话 ID（新会话由服务端创建）。
 */
@Data
public class StreamSessionMeta {
    private String type = "session";
    private Long conversationId;

    public StreamSessionMeta of(Long conversationId) {
        this.conversationId = conversationId;
        return this;
    }
}
