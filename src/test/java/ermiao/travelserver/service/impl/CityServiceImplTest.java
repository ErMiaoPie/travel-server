package ermiao.travelserver.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import ermiao.travelserver.config.CityProperties;
import ermiao.travelserver.entity.City;
import ermiao.travelserver.mapper.CityMapper;
import ermiao.travelserver.response.CityResponse;
import ermiao.travelserver.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CityServiceImplTest {

    private static final String LIST_KEY = "travel:city:list:v1";
    private static final String HOT_KEY = "travel:city:hot:v1";

    @Mock
    private CityMapper cityMapper;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private ObjectMapper objectMapper;
    private CityServiceImpl cityService;

    @BeforeAll
    static void initTableInfo() {
        MybatisPlusTestSupport.initTableInfo(City.class);
    }

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        CityProperties properties = new CityProperties();
        properties.setCacheTtl(Duration.ofMinutes(30));
        cityService = new CityServiceImpl(cityMapper, stringRedisTemplate, objectMapper, properties);
    }

    @Test
    void listCities_shouldReturnCachedValue_andSkipDatabase() throws Exception {
        CityResponse cached = new CityResponse();
        cached.setId(1L);
        cached.setName("杭州");
        cached.setHot(true);
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(LIST_KEY)).thenReturn(objectMapper.writeValueAsString(List.of(cached)));

        List<CityResponse> result = cityService.listCities();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("杭州");
        assertThat(result.get(0).getHot()).isTrue();
        verify(cityMapper, never()).selectList(any());
        verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void listCities_shouldLoadFromDatabase_andWriteCacheOnMiss() {
        City city = city(1L, "杭州", 1);
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(LIST_KEY)).thenReturn(null);
        when(cityMapper.selectList(any())).thenReturn(List.of(city));

        List<CityResponse> result = cityService.listCities();

        assertThat(result).extracting(CityResponse::getName).containsExactly("杭州");
        verify(valueOperations).set(eq(LIST_KEY), anyString(), eq(Duration.ofMinutes(30)));
    }

    @Test
    void listCities_shouldFallbackToDatabase_whenRedisReadFails() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(LIST_KEY)).thenThrow(new RuntimeException("redis down"));
        when(cityMapper.selectList(any())).thenReturn(List.of(city(2L, "成都", 0)));

        List<CityResponse> result = cityService.listCities();

        assertThat(result).extracting(CityResponse::getName).containsExactly("成都");
        verify(cityMapper).selectList(any());
    }

    @Test
    void listCities_shouldStillReturnData_whenRedisWriteFails() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(LIST_KEY)).thenReturn(null);
        when(cityMapper.selectList(any())).thenReturn(List.of(city(3L, "西安", 1)));
        org.mockito.Mockito.doThrow(new RuntimeException("write failed"))
                .when(valueOperations).set(eq(LIST_KEY), anyString(), any(Duration.class));

        List<CityResponse> result = cityService.listCities();

        assertThat(result).extracting(CityResponse::getName).containsExactly("西安");
    }

    @Test
    void listHotCities_shouldUseHotCacheKey() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(HOT_KEY)).thenReturn(null);
        when(cityMapper.selectList(any())).thenReturn(List.of(city(1L, "杭州", 1)));

        List<CityResponse> result = cityService.listHotCities();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getHot()).isTrue();
        verify(valueOperations).set(eq(HOT_KEY), anyString(), eq(Duration.ofMinutes(30)));
    }

    @Test
    void evictCache_shouldDeleteBothKeys() {
        cityService.evictCache();

        verify(stringRedisTemplate).delete(List.of(LIST_KEY, HOT_KEY));
    }

    @Test
    void evictCache_shouldSwallowRedisFailure() {
        when(stringRedisTemplate.delete(anyList())).thenThrow(new RuntimeException("redis down"));

        cityService.evictCache();
    }

    private static City city(Long id, String name, int hot) {
        City city = new City();
        city.setId(id);
        city.setName(name);
        city.setProvince("浙江省");
        city.setHot(hot);
        city.setStatus("ACTIVE");
        return city;
    }
}
