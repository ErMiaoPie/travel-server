package ermiao.travelserver.response;

import lombok.Data;

@Data
public class StreamChunk {
    private String type = "chunk";
    private String content;

    public StreamChunk of(String content) {
        this.content = content;
        return this;
    }
}
