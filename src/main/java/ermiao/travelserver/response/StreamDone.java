package ermiao.travelserver.response;

import lombok.Data;

@Data
public class StreamDone {
    private String type = "done";
    private Boolean done = true;
    private Long conversationId;

    public StreamDone of(Long conversationId) {
        this.conversationId = conversationId;
        return this;
    }
}
