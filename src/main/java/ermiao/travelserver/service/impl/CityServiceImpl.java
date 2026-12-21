package ermiao.travelserver.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import ermiao.travelserver.common.CityStatus;
import ermiao.travelserver.config.CityProperties;
import ermiao.travelserver.entity.City;
import ermiao.travelserver.mapper.CityMapper;
import ermiao.travelserver.response.CityResponse;
import ermiao.travelserver.service.CityService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.function.Supplier;

/**
 * 城市查询 + Redis 缓存（Cache-Aside）。
 * <p>
 * 缓存键不存在时查库并回填；Redis 不可用时只记录告警并降级查库，不影响接口可用性。
 */
@Service
@RequiredArgsConstructor
public class CityServiceImpl implements CityService {

    private static final Logger log = LoggerFactory.getLogger(CityServiceImpl.class);
    private static final String CITY_LIST_CACHE_KEY = "travel:city:list:v1";
    private static final String CITY_HOT_CACHE_KEY = "travel:city:hot:v1";

    private final CityMapper cityMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final CityProperties cityProperties;

    @Override
    public List<CityResponse> listCities() {
        return getOrLoad(CITY_LIST_CACHE_KEY, new TypeReference<List<CityResponse>>() {
        }, this::loadActiveCities);
    }

    @Override
    public List<CityResponse> listHotCities() {
        return getOrLoad(CITY_HOT_CACHE_KEY, new TypeReference<List<CityResponse>>() {
        }, this::loadHotCities);
    }

    @Override
    public void evictCache() {
        try {
            stringRedisTemplate.delete(List.of(CITY_LIST_CACHE_KEY, CITY_HOT_CACHE_KEY));
        } catch (Exception e) {
            log.warn("清理城市缓存失败: key={},{} reason={}",
                    CITY_LIST_CACHE_KEY, CITY_HOT_CACHE_KEY, e.getMessage());
        }
    }

    private List<CityResponse> loadActiveCities() {
        return cityMapper.selectList(Wrappers.<City>lambdaQuery()
                        .eq(City::getStatus, CityStatus.ACTIVE.name())
                        .orderByAsc(City::getId))
                .stream()
                .map(CityResponse::from)
                .toList();
    }

    private List<CityResponse> loadHotCities() {
        return cityMapper.selectList(Wrappers.<City>lambdaQuery()
                        .eq(City::getStatus, CityStatus.ACTIVE.name())
                        .eq(City::getHot, 1)
                        .orderByAsc(City::getId))
                .stream()
                .map(CityResponse::from)
                .toList();
    }

    private <T> List<T> getOrLoad(String key, TypeReference<List<T>> type, Supplier<List<T>> loader) {
        try {
            String cached = stringRedisTemplate.opsForValue().get(key);
            if (cached != null) {
                return objectMapper.readValue(cached, type);
            }
        } catch (Exception e) {
            log.warn("读取 Redis 缓存失败，回退数据库: key={}, reason={}", key, e.getMessage());
        }

        List<T> data = loader.get();
        try {
            stringRedisTemplate.opsForValue().set(
                    key,
                    objectMapper.writeValueAsString(data),
                    cityProperties.getCacheTtl());
        } catch (Exception e) {
            log.warn("写入 Redis 缓存失败: key={}, reason={}", key, e.getMessage());
        }
        return data;
    }
}
