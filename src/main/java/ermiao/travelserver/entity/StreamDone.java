package ermiao.travelserver.entity;

import lombok.Data;

@Data
public class StreamDone {
    private Boolean done = true;
    public StreamDone of() {
        return this;
    }
}
