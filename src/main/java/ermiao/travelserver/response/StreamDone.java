package ermiao.travelserver.response;

import lombok.Data;

@Data
public class StreamDone {
    private Boolean done = true;
    public StreamDone of() {
        return this;
    }
}
