package ermiao.travelserver.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.entity.SysUser;
import ermiao.travelserver.entity.TravelPlan;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.SysUserMapper;
import ermiao.travelserver.mapper.TravelPlanMapper;
import ermiao.travelserver.response.AdminTravelPlanDetailResponse;
import ermiao.travelserver.response.AdminTravelPlanResponse;
import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.response.TravelRecommend;
import ermiao.travelserver.security.AdminGuard;
import ermiao.travelserver.service.AdminPlanService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminPlanServiceImpl implements AdminPlanService {

    private static final Logger log = LoggerFactory.getLogger(AdminPlanServiceImpl.class);
    private static final long MAX_PAGE_SIZE = 50;

    private final AdminGuard adminGuard;
    private final TravelPlanMapper planMapper;
    private final SysUserMapper userMapper;
    private final ObjectMapper objectMapper;

    @Override
    public PageResponse<AdminTravelPlanResponse> pagePlans(Long operatorId, long page, long size,
                                                           String keyword, Long userId) {
        adminGuard.requireAdmin(operatorId);
        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(ErrorCode.PARAM_ERROR);
        }
        String keywordFilter = StringUtils.hasText(keyword) ? keyword.trim() : null;

        Page<TravelPlan> result = planMapper.selectPage(
                Page.of(page, size),
                Wrappers.<TravelPlan>lambdaQuery()
                        .eq(userId != null, TravelPlan::getUserId, userId)
                        .and(keywordFilter != null, wrapper -> wrapper
                                .like(TravelPlan::getCity, keywordFilter)
                                .or()
                                .like(TravelPlan::getTitle, keywordFilter))
                        .orderByDesc(TravelPlan::getCreatedAt)
                        .orderByDesc(TravelPlan::getId));

        List<TravelPlan> plans = result.getRecords();
        Map<Long, String> usernames = loadUsernames(plans);
        List<AdminTravelPlanResponse> records = plans.stream()
                .map(plan -> AdminTravelPlanResponse.from(plan, usernames.get(plan.getUserId())))
                .toList();
        return PageResponse.of(result.getCurrent(), result.getSize(), result.getTotal(), records);
    }

    @Override
    public AdminTravelPlanDetailResponse getPlan(Long operatorId, Long planId) {
        adminGuard.requireAdmin(operatorId);
        TravelPlan plan = planMapper.selectById(planId);
        if (plan == null) {
            throw new BusinessException(ErrorCode.PLAN_NOT_FOUND);
        }
        return AdminTravelPlanDetailResponse.from(plan, findUsername(plan.getUserId()),
                readContent(planId, plan.getContentJson()));
    }

    @Override
    public void deletePlan(Long operatorId, Long planId) {
        adminGuard.requireAdmin(operatorId);
        int rows = planMapper.deleteById(planId);
        if (rows == 0) {
            throw new BusinessException(ErrorCode.PLAN_NOT_FOUND);
        }
        log.info("管理端删除行程: operatorId={}, planId={}", operatorId, planId);
    }

    private Map<Long, String> loadUsernames(List<TravelPlan> plans) {
        Set<Long> userIds = plans.stream()
                .map(TravelPlan::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getId, SysUser::getUsername));
    }

    private String findUsername(Long userId) {
        if (userId == null) {
            return null;
        }
        SysUser user = userMapper.selectById(userId);
        return user == null ? null : user.getUsername();
    }

    private TravelRecommend readContent(Long planId, String contentJson) {
        try {
            return objectMapper.readValue(contentJson, TravelRecommend.class);
        } catch (JsonProcessingException e) {
            log.error("解析行程内容失败: planId={}", planId, e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, e);
        }
    }
}
