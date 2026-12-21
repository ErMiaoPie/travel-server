package ermiao.travelserver.service.impl;

import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.entity.City;
import ermiao.travelserver.entity.UserFootprint;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.CityMapper;
import ermiao.travelserver.mapper.UserFootprintMapper;
import ermiao.travelserver.response.FootprintResponse;
import ermiao.travelserver.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FootprintServiceImplTest {

    @Mock
    private UserFootprintMapper footprintMapper;
    @Mock
    private CityMapper cityMapper;

    private FootprintServiceImpl footprintService;

    @BeforeAll
    static void initTableInfo() {
        MybatisPlusTestSupport.initTableInfo(UserFootprint.class, City.class);
    }

    @BeforeEach
    void setUp() {
        footprintService = new FootprintServiceImpl(footprintMapper, cityMapper);
    }

    @Test
    void listFootprints_empty_shouldReturnEmptyWithoutCityQuery() {
        when(footprintMapper.selectList(any())).thenReturn(List.of());

        List<FootprintResponse> result = footprintService.listFootprints(1L);

        assertThat(result).isEmpty();
        verify(cityMapper, never()).selectBatchIds(any());
    }

    @Test
    void listFootprints_shouldSkipFootprintsWhoseCityIsMissing() {
        UserFootprint fp1 = footprint(1L, 1L, 10L);
        UserFootprint fp2 = footprint(2L, 1L, 20L);
        when(footprintMapper.selectList(any())).thenReturn(List.of(fp1, fp2));
        when(cityMapper.selectBatchIds(any())).thenReturn(List.of(city(10L, "杭州", "ACTIVE")));

        List<FootprintResponse> result = footprintService.listFootprints(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCityName()).isEqualTo("杭州");
        assertThat(result.get(0).getProvince()).isEqualTo("浙江省");
    }

    @Test
    void checkIn_cityMissingOrDisabled_shouldThrowCityNotFound() {
        when(cityMapper.selectById(10L)).thenReturn(null);
        City disabled = city(11L, "停用城", "DISABLED");
        when(cityMapper.selectById(11L)).thenReturn(disabled);

        assertThatThrownBy(() -> footprintService.checkIn(1L, 10L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.CITY_NOT_FOUND);
        assertThatThrownBy(() -> footprintService.checkIn(1L, 11L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.CITY_NOT_FOUND);
        verify(footprintMapper, never()).insert(any(UserFootprint.class));
    }

    @Test
    void checkIn_existingFootprint_shouldBeIdempotent() {
        City city = city(10L, "杭州", "ACTIVE");
        UserFootprint existing = footprint(5L, 1L, 10L);
        when(cityMapper.selectById(10L)).thenReturn(city);
        when(footprintMapper.selectOne(any())).thenReturn(existing);

        FootprintResponse response = footprintService.checkIn(1L, 10L);

        assertThat(response.getId()).isEqualTo(5L);
        assertThat(response.getCityName()).isEqualTo("杭州");
        verify(footprintMapper, never()).insert(any(UserFootprint.class));
    }

    @Test
    void checkIn_newFootprint_shouldInsert() {
        City city = city(10L, "杭州", "ACTIVE");
        when(cityMapper.selectById(10L)).thenReturn(city);
        when(footprintMapper.selectOne(any())).thenReturn(null);
        doAnswer(invocation -> {
            UserFootprint footprint = invocation.getArgument(0);
            footprint.setId(7L);
            footprint.setVisitedAt(LocalDateTime.now());
            return 1;
        }).when(footprintMapper).insert(any(UserFootprint.class));

        FootprintResponse response = footprintService.checkIn(1L, 10L);

        assertThat(response.getId()).isEqualTo(7L);
        assertThat(response.getCityId()).isEqualTo(10L);
        assertThat(response.getCityName()).isEqualTo("杭州");
        verify(footprintMapper).insert(any(UserFootprint.class));
    }

    @Test
    void checkIn_concurrentDuplicate_shouldRecoverExistingRow() {
        City city = city(10L, "杭州", "ACTIVE");
        UserFootprint existing = footprint(5L, 1L, 10L);
        when(cityMapper.selectById(10L)).thenReturn(city);
        when(footprintMapper.selectOne(any())).thenReturn(null, existing);
        when(footprintMapper.insert(any(UserFootprint.class))).thenThrow(new DuplicateKeyException("dup"));

        FootprintResponse response = footprintService.checkIn(1L, 10L);

        assertThat(response.getId()).isEqualTo(5L);
    }

    @Test
    void checkIn_concurrentDuplicateWithoutRow_shouldRethrow() {
        City city = city(10L, "杭州", "ACTIVE");
        when(cityMapper.selectById(10L)).thenReturn(city);
        when(footprintMapper.selectOne(any())).thenReturn(null);
        when(footprintMapper.insert(any(UserFootprint.class))).thenThrow(new DuplicateKeyException("dup"));

        assertThatThrownBy(() -> footprintService.checkIn(1L, 10L))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void remove_noRows_shouldThrowFootprintNotFound() {
        when(footprintMapper.delete(any())).thenReturn(0);

        assertThatThrownBy(() -> footprintService.remove(1L, 10L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.FOOTPRINT_NOT_FOUND);
    }

    @Test
    void remove_success() {
        when(footprintMapper.delete(any())).thenReturn(1);

        footprintService.remove(1L, 10L);

        verify(footprintMapper).delete(any());
    }

    private static UserFootprint footprint(Long id, Long userId, Long cityId) {
        UserFootprint footprint = new UserFootprint();
        footprint.setId(id);
        footprint.setUserId(userId);
        footprint.setCityId(cityId);
        footprint.setVisitedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
        return footprint;
    }

    private static City city(Long id, String name, String status) {
        City city = new City();
        city.setId(id);
        city.setName(name);
        city.setProvince("浙江省");
        city.setStatus(status);
        return city;
    }
}
