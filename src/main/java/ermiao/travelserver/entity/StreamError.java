package ermiao.travelserver.entity;

import lombok.Data;

@Data
public class StreamError {
    private String error;

    public StreamError of(String error) {
        this.error = error;
        return this;
    }
}
