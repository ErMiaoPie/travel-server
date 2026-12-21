package ermiao.travelserver.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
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
import ermiao.travelserver.service.AdminCityService;
import ermiao.travelserver.service.CityService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AdminCityServiceImpl implements AdminCityService {

    private static final Logger log = LoggerFactory.getLogger(AdminCityServiceImpl.class);
    private static final long MAX_PAGE_SIZE = 50;

    private final AdminGuard adminGuard;
    private final CityMapper cityMapper;
    private final CityService cityService;

    @Override
    public PageResponse<AdminCityResponse> pageCities(Long operatorId, long page, long size,
                                                      String keyword, String status) {
        adminGuard.requireAdmin(operatorId);
        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(ErrorCode.PARAM_ERROR);
        }
        String statusFilter = StringUtils.hasText(status) ? parseStatus(status) : null;
        String keywordFilter = StringUtils.hasText(keyword) ? keyword.trim() : null;

        Page<City> result = cityMapper.selectPage(
                Page.of(page, size),
                Wrappers.<City>lambdaQuery()
                        .eq(statusFilter != null, City::getStatus, statusFilter)
                        .and(keywordFilter != null, wrapper -> wrapper
                                .like(City::getName, keywordFilter)
                                .or()
                                .like(City::getProvince, keywordFilter))
                        .orderByAsc(City::getId));

        List<AdminCityResponse> records = result.getRecords().stream()
                .map(AdminCityResponse::from)
                .toList();
        return PageResponse.of(result.getCurrent(), result.getSize(), result.getTotal(), records);
    }

    @Override
    public AdminCityResponse createCity(Long operatorId, CitySaveRequest request) {
        adminGuard.requireAdmin(operatorId);
        String name = request.getName().trim();
        City existing = cityMapper.selectAnyByName(name);
        if (existing != null) {
            // 未删除的同名城市直接拒绝；已逻辑删除的同名城市仍占用唯一索引 uk_name，这里复用该记录恢复为启用
            if (Integer.valueOf(0).equals(existing.getDeleted())) {
                throw new BusinessException(ErrorCode.CITY_NAME_EXISTS);
            }
            return restoreCity(operatorId, existing.getId(), name, request);
        }

        City city = new City();
        city.setName(name);
        city.setProvince(trimOrDefault(request.getProvince(), ""));
        city.setCoverUrl(trimToNull(request.getCoverUrl()));
        city.setHot(Boolean.TRUE.equals(request.getHot()) ? 1 : 0);
        city.setDescription(trimOrDefault(request.getDescription(), ""));
        city.setStatus(request.getStatus() == null
                ? CityStatus.ACTIVE.name() : parseStatus(request.getStatus()));
        city.setDeleted(0);
        try {
            cityMapper.insert(city);
        } catch (DuplicateKeyException e) {
            // 并发新增同名城市时由唯一索引兜底
            throw new BusinessException(ErrorCode.CITY_NAME_EXISTS);
        }
        cityService.evictCache();
        log.info("管理端新增城市: operatorId={}, cityId={}, name={}", operatorId, city.getId(), name);
        return AdminCityResponse.from(cityMapper.selectById(city.getId()));
    }

    private AdminCityResponse restoreCity(Long operatorId, Long cityId, String name, CitySaveRequest request) {
        City restored = new City();
        restored.setId(cityId);
        restored.setName(name);
        restored.setProvince(trimOrDefault(request.getProvince(), ""));
        restored.setCoverUrl(trimToNull(request.getCoverUrl()));
        restored.setHot(Boolean.TRUE.equals(request.getHot()) ? 1 : 0);
        restored.setDescription(trimOrDefault(request.getDescription(), ""));
        restored.setStatus(request.getStatus() == null
                ? CityStatus.ACTIVE.name() : parseStatus(request.getStatus()));
        int rows;
        try {
            rows = cityMapper.restoreDeleted(restored);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.CITY_NAME_EXISTS);
        }
        if (rows == 0) {
            throw new BusinessException(ErrorCode.CITY_NAME_EXISTS);
        }
        cityService.evictCache();
        log.info("管理端恢复已删除城市: operatorId={}, cityId={}, name={}", operatorId, cityId, name);
        return AdminCityResponse.from(cityMapper.selectById(cityId));
    }

    @Override
    public AdminCityResponse updateCity(Long operatorId, Long cityId, CitySaveRequest request) {
        adminGuard.requireAdmin(operatorId);
        City existing = cityMapper.selectById(cityId);
        if (existing == null) {
            throw new BusinessException(ErrorCode.CITY_NOT_FOUND);
        }
        String name = request.getName().trim();
        if (!name.equals(existing.getName()) && nameExists(name, cityId)) {
            throw new BusinessException(ErrorCode.CITY_NAME_EXISTS);
        }

        City patch = new City();
        patch.setId(cityId);
        patch.setName(name);
        if (request.getProvince() != null) {
            patch.setProvince(request.getProvince().trim());
        }
        if (request.getCoverUrl() != null) {
            patch.setCoverUrl(request.getCoverUrl().trim());
        }
        if (request.getHot() != null) {
            patch.setHot(request.getHot() ? 1 : 0);
        }
        if (request.getDescription() != null) {
            patch.setDescription(request.getDescription().trim());
        }
        if (request.getStatus() != null) {
            patch.setStatus(parseStatus(request.getStatus()));
        }
        try {
            cityMapper.updateById(patch);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.CITY_NAME_EXISTS);
        }
        cityService.evictCache();
        log.info("管理端修改城市: operatorId={}, cityId={}", operatorId, cityId);
        return AdminCityResponse.from(cityMapper.selectById(cityId));
    }

    @Override
    public void deleteCity(Long operatorId, Long cityId) {
        adminGuard.requireAdmin(operatorId);
        City existing = cityMapper.selectById(cityId);
        if (existing == null) {
            throw new BusinessException(ErrorCode.CITY_NOT_FOUND);
        }
        cityMapper.deleteById(cityId);
        cityService.evictCache();
        log.info("管理端删除城市: operatorId={}, cityId={}, name={}", operatorId, cityId, existing.getName());
    }

    private boolean nameExists(String name, Long excludeId) {
        City existing = cityMapper.selectAnyByName(name);
        return existing != null && (excludeId == null || !existing.getId().equals(excludeId));
    }

    private String parseStatus(String status) {
        try {
            return CityStatus.valueOf(status.trim().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BusinessException(ErrorCode.PARAM_ERROR);
        }
    }

    private String trimOrDefault(String value, String defaultValue) {
        return value == null ? defaultValue : value.trim();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
