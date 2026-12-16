package ermiao.travelserver.service;

/**
 * 接口限流：按 key 做滑动窗口计数。
 */
public interface RateLimitService {

    /**
     * 尝试获取一次访问许可。
     *
     * @return true 允许访问；false 触发限流
     */
    boolean tryAcquire(String key);
}
