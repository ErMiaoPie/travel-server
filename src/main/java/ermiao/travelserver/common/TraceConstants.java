package ermiao.travelserver.common;

/**
 * 链路追踪相关常量，供 filter 与统一响应结构共用。
 */
public final class TraceConstants {

    public static final String TRACE_ID = "traceId";
    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    private TraceConstants() {
    }
}
