package ermiao.travelserver.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import ermiao.travelserver.common.CityStatus;
import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.entity.City;
import ermiao.travelserver.entity.UserFootprint;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.CityMapper;
import ermiao.travelserver.mapper.UserFootprintMapper;
import ermiao.travelserver.response.FootprintResponse;
import ermiao.travelserver.service.FootprintService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FootprintServiceImpl implements FootprintService {

    private static final Logger log = LoggerFactory.getLogger(FootprintServiceImpl.class);

    private final UserFootprintMapper footprintMapper;
    private final CityMapper cityMapper;

    @Override
    public List<FootprintResponse> listFootprints(Long userId) {
        List<UserFootprint> footprints = footprintMapper.selectList(Wrappers.<UserFootprint>lambdaQuery()
                .eq(UserFootprint::getUserId, userId)
                .orderByDesc(UserFootprint::getVisitedAt)
                .orderByDesc(UserFootprint::getId));
        if (footprints.isEmpty()) {
            return List.of();
        }

        List<Long> cityIds = footprints.stream()
                .map(UserFootprint::getCityId)
                .distinct()
                .toList();
        Map<Long, City> cityMap = cityMapper.selectBatchIds(cityIds).stream()
                .collect(Collectors.toMap(City::getId, Function.identity()));

        List<FootprintResponse> result = new ArrayList<>(footprints.size());
        for (UserFootprint footprint : footprints) {
            City city = cityMap.get(footprint.getCityId());
            if (city != null) {
                result.add(FootprintResponse.from(footprint, city));
            }
        }
        return result;
    }

    @Override
    public FootprintResponse checkIn(Long userId, Long cityId) {
        City city = cityMapper.selectById(cityId);
        if (city == null || !CityStatus.ACTIVE.name().equals(city.getStatus())) {
            throw new BusinessException(ErrorCode.CITY_NOT_FOUND);
        }

        UserFootprint existing = findFootprint(userId, cityId);
        if (existing != null) {
            return FootprintResponse.from(existing, city);
        }

        UserFootprint footprint = new UserFootprint();
        footprint.setUserId(userId);
        footprint.setCityId(cityId);
        footprint.setVisitedAt(LocalDateTime.now());
        try {
            footprintMapper.insert(footprint);
        } catch (DuplicateKeyException e) {
            // 并发重复打卡由唯一索引 uk_user_city 兜底，回到幂等语义
            existing = findFootprint(userId, cityId);
            if (existing == null) {
                throw e;
            }
            return FootprintResponse.from(existing, city);
        }
        log.info("足迹打卡成功: userId={}, cityId={}", userId, cityId);
        return FootprintResponse.from(footprint, city);
    }

    @Override
    public void remove(Long userId, Long cityId) {
        int rows = footprintMapper.delete(Wrappers.<UserFootprint>lambdaQuery()
                .eq(UserFootprint::getUserId, userId)
                .eq(UserFootprint::getCityId, cityId));
        if (rows == 0) {
            throw new BusinessException(ErrorCode.FOOTPRINT_NOT_FOUND);
        }
        log.info("足迹已取消: userId={}, cityId={}", userId, cityId);
    }

    private UserFootprint findFootprint(Long userId, Long cityId) {
        return footprintMapper.selectOne(Wrappers.<UserFootprint>lambdaQuery()
                .eq(UserFootprint::getUserId, userId)
                .eq(UserFootprint::getCityId, cityId));
    }
}
