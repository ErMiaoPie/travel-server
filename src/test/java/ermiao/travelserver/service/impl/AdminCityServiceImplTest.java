package ermiao.travelserver.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import ermiao.travelserver.common.CityStatus;
import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.entity.City;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.CityMapper;
import ermiao.travelserver.request.CitySaveRequest;
import ermiao.travelserver.response.AdminCityResponse;
import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.security.AdminGuard;
import ermiao.travelserver.service.CityService;
import ermiao.travelserver.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminCityServiceImplTest {

    @Mock
    private AdminGuard adminGuard;
    @Mock
    private CityMapper cityMapper;
    @Mock
    private CityService cityService;

    private AdminCityServiceImpl adminCityService;

    @BeforeAll
    static void initTableInfo() {
        MybatisPlusTestSupport.initTableInfo(City.class);
    }

    @BeforeEach
    void setUp() {
        adminCityService = new AdminCityServiceImpl(adminGuard, cityMapper, cityService);
    }

    @Test
    void pageCities_nonAdmin_shouldPropagateForbidden() {
        doThrow(new BusinessException(ErrorCode.FORBIDDEN)).when(adminGuard).requireAdmin(1L);

        assertThatThrownBy(() -> adminCityService.pageCities(1L, 1, 10, null, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    void pageCities_invalidParamsOrStatus_shouldThrowParamError() {
        assertThatThrownBy(() -> adminCityService.pageCities(1L, 0, 10, null, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
        assertThatThrownBy(() -> adminCityService.pageCities(1L, 1, 51, null, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
        assertThatThrownBy(() -> adminCityService.pageCities(1L, 1, 10, null, "UNKNOWN"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
    }

    @Test
    @SuppressWarnings("unchecked")
    void pageCities_success_shouldFilterAndMap() {
        Page<City> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(city(1L, "杭州", 0)));
        doReturn(page).when(cityMapper).selectPage(any(), any());

        PageResponse<AdminCityResponse> response =
                adminCityService.pageCities(1L, 1, 10, " 杭 ", " active ");

        assertThat(response.getTotal()).isEqualTo(1);
        assertThat(response.getRecords()).extracting(AdminCityResponse::getName).containsExactly("杭州");
        verify(adminGuard).requireAdmin(1L);
    }

    @Test
    void createCity_existingActiveName_shouldThrowNameExists() {
        when(cityMapper.selectAnyByName("杭州")).thenReturn(city(1L, "杭州", 0));

        assertThatThrownBy(() -> adminCityService.createCity(1L, request(" 杭州 ")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.CITY_NAME_EXISTS);
        verify(cityMapper, never()).insert(any(City.class));
        verify(cityService, never()).evictCache();
    }

    @Test
    void createCity_existingDeletedName_shouldRestoreRecord() {
        City deleted = city(5L, "苏州", 1);
        when(cityMapper.selectAnyByName("苏州")).thenReturn(deleted);
        when(cityMapper.restoreDeleted(any(City.class))).thenReturn(1);
        City restored = city(5L, "苏州", 0);
        restored.setHot(1);
        when(cityMapper.selectById(5L)).thenReturn(restored);

        AdminCityResponse response = adminCityService.createCity(1L, request("苏州"));

        assertThat(response.getId()).isEqualTo(5L);
        assertThat(response.getHot()).isTrue();
        verify(cityMapper).restoreDeleted(any(City.class));
        verify(cityMapper, never()).insert(any(City.class));
        verify(cityService).evictCache();
    }

    @Test
    void createCity_restoreAffectsNoRows_shouldThrowNameExists() {
        when(cityMapper.selectAnyByName("苏州")).thenReturn(city(5L, "苏州", 1));
        when(cityMapper.restoreDeleted(any(City.class))).thenReturn(0);

        assertThatThrownBy(() -> adminCityService.createCity(1L, request("苏州")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.CITY_NAME_EXISTS);
        verify(cityService, never()).evictCache();
    }

    @Test
    void createCity_success_shouldInsertWithDefaultsAndEvictCache() {
        CitySaveRequest request = request("  苏州 ");
        request.setProvince(" 江苏省 ");
        request.setCoverUrl(" https://example.com/sz.png ");
        request.setHot(true);
        request.setDescription(" 园林之城 ");
        when(cityMapper.selectAnyByName("苏州")).thenReturn(null);
        doAnswer(invocation -> {
            City city = invocation.getArgument(0);
            city.setId(11L);
            return 1;
        }).when(cityMapper).insert(any(City.class));
        City saved = city(11L, "苏州", 0);
        saved.setHot(1);
        saved.setProvince("江苏省");
        when(cityMapper.selectById(11L)).thenReturn(saved);

        AdminCityResponse response = adminCityService.createCity(1L, request);

        ArgumentCaptor<City> captor = ArgumentCaptor.forClass(City.class);
        verify(cityMapper).insert(captor.capture());
        City city = captor.getValue();
        assertThat(city.getName()).isEqualTo("苏州");
        assertThat(city.getProvince()).isEqualTo("江苏省");
        assertThat(city.getCoverUrl()).isEqualTo("https://example.com/sz.png");
        assertThat(city.getHot()).isEqualTo(1);
        assertThat(city.getDescription()).isEqualTo("园林之城");
        assertThat(city.getStatus()).isEqualTo(CityStatus.ACTIVE.name());
        assertThat(city.getDeleted()).isZero();
        assertThat(response.getId()).isEqualTo(11L);
        verify(cityService).evictCache();
    }

    @Test
    void createCity_concurrentDuplicate_shouldThrowNameExists() {
        when(cityMapper.selectAnyByName("苏州")).thenReturn(null);
        when(cityMapper.insert(any(City.class))).thenThrow(new DuplicateKeyException("dup"));

        assertThatThrownBy(() -> adminCityService.createCity(1L, request("苏州")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.CITY_NAME_EXISTS);
        verify(cityService, never()).evictCache();
    }

    @Test
    void createCity_invalidStatus_shouldThrowParamError() {
        CitySaveRequest request = request("苏州");
        request.setStatus("BAD");
        when(cityMapper.selectAnyByName("苏州")).thenReturn(null);

        assertThatThrownBy(() -> adminCityService.createCity(1L, request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
    }

    @Test
    void updateCity_notFound_shouldThrowCityNotFound() {
        when(cityMapper.selectById(99L)).thenReturn(null);

        assertThatThrownBy(() -> adminCityService.updateCity(1L, 99L, request("杭州")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.CITY_NOT_FOUND);
    }

    @Test
    void updateCity_renameToExistingName_shouldThrowNameExists() {
        when(cityMapper.selectById(1L)).thenReturn(city(1L, "杭州", 0));
        when(cityMapper.selectAnyByName("苏州")).thenReturn(city(2L, "苏州", 0));

        assertThatThrownBy(() -> adminCityService.updateCity(1L, 1L, request("苏州")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.CITY_NAME_EXISTS);
        verify(cityMapper, never()).updateById(any(City.class));
    }

    @Test
    void updateCity_success_shouldPatchChangedFieldsAndEvictCache() {
        City updated = city(1L, "杭州", 0);
        updated.setHot(1);
        updated.setStatus(CityStatus.DISABLED.name());
        when(cityMapper.selectById(1L)).thenReturn(city(1L, "杭州", 0), updated);

        CitySaveRequest request = request("杭州");
        request.setHot(true);
        request.setStatus("disabled");
        request.setProvince(" 浙江省 ");
        AdminCityResponse response = adminCityService.updateCity(1L, 1L, request);

        ArgumentCaptor<City> captor = ArgumentCaptor.forClass(City.class);
        verify(cityMapper).updateById(captor.capture());
        City patch = captor.getValue();
        assertThat(patch.getId()).isEqualTo(1L);
        assertThat(patch.getHot()).isEqualTo(1);
        assertThat(patch.getStatus()).isEqualTo(CityStatus.DISABLED.name());
        assertThat(patch.getProvince()).isEqualTo("浙江省");
        assertThat(response.getHot()).isTrue();
        verify(cityService).evictCache();
    }

    @Test
    void updateCity_duplicateKeyOnUpdate_shouldThrowNameExists() {
        when(cityMapper.selectById(1L)).thenReturn(city(1L, "杭州", 0));
        when(cityMapper.updateById(any(City.class))).thenThrow(new DuplicateKeyException("dup"));

        assertThatThrownBy(() -> adminCityService.updateCity(1L, 1L, request("杭州")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.CITY_NAME_EXISTS);
        verify(cityService, never()).evictCache();
    }

    @Test
    void deleteCity_notFound_shouldThrowCityNotFound() {
        when(cityMapper.selectById(99L)).thenReturn(null);

        assertThatThrownBy(() -> adminCityService.deleteCity(1L, 99L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.CITY_NOT_FOUND);
    }

    @Test
    void deleteCity_success_shouldDeleteAndEvictCache() {
        when(cityMapper.selectById(1L)).thenReturn(city(1L, "杭州", 0));

        adminCityService.deleteCity(1L, 1L);

        verify(cityMapper).deleteById(1L);
        verify(cityService).evictCache();
    }

    private static CitySaveRequest request(String name) {
        CitySaveRequest request = new CitySaveRequest();
        request.setName(name);
        return request;
    }

    private static City city(Long id, String name, int deleted) {
        City city = new City();
        city.setId(id);
        city.setName(name);
        city.setProvince("浙江省");
        city.setHot(0);
        city.setStatus(CityStatus.ACTIVE.name());
        city.setDeleted(deleted);
        return city;
    }
}
