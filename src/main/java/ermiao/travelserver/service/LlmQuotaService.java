package ermiao.travelserver.service;

/**
 * LLM 每日配额：每个用户每天可调用 LLM 的次数限制。
 */
public interface LlmQuotaService {

    /**
     * 占用一次当日配额，超出限制时抛出 {@code QUOTA_EXCEEDED}。
     */
    void acquire(Long userId);

    /**
     * 归还一次配额（仅用于已占用但最终未发起 LLM 调用的场景，如参数/会话校验失败、线程池拒绝）。
     */
    void release(Long userId);
}
