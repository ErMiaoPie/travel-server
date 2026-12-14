package ermiao.travelserver.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.TravelPlanStatus;
import ermiao.travelserver.entity.TravelPlan;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.TravelPlanMapper;
import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.response.TravelPlanDetailResponse;
import ermiao.travelserver.response.TravelPlanSummaryResponse;
import ermiao.travelserver.response.TravelRecommend;
import ermiao.travelserver.service.TravelPlanService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TravelPlanServiceImpl implements TravelPlanService {

    private static final Logger log = LoggerFactory.getLogger(TravelPlanServiceImpl.class);
    private static final long MAX_PAGE_SIZE = 50;

    private final TravelPlanMapper planMapper;
    private final ObjectMapper objectMapper;

    @Override
    public TravelPlanDetailResponse saveGenerated(Long userId, String city, Integer days,
                                                  BigDecimal budget, TravelRecommend content) {
        String normalizedCity = city.trim();
        TravelPlan plan = new TravelPlan();
        plan.setUserId(userId);
        // 城市/天数/预算以用户请求为准，避免 LLM 返回缺字段或与请求不一致
        plan.setCity(normalizedCity);
        plan.setDays(days);
        plan.setBudget(budget);
        plan.setTitle(normalizedCity + days + "日游");
        plan.setContentJson(writeContent(content));
        plan.setStatus(TravelPlanStatus.ACTIVE.name());
        plan.setDeleted(0);

        planMapper.insert(plan);
        log.info("行程已保存: id={}, userId={}, city={}, days={}", plan.getId(), userId, normalizedCity, days);
        return TravelPlanDetailResponse.from(plan, content);
    }

    @Override
    public PageResponse<TravelPlanSummaryResponse> pageByUser(Long userId, long page, long size) {
        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(ErrorCode.PARAM_ERROR);
        }

        Page<TravelPlan> result = planMapper.selectPage(
                Page.of(page, size),
                Wrappers.<TravelPlan>lambdaQuery()
                        .eq(TravelPlan::getUserId, userId)
                        .orderByDesc(TravelPlan::getCreatedAt)
                        .orderByDesc(TravelPlan::getId));

        List<TravelPlanSummaryResponse> records = result.getRecords().stream()
                .map(TravelPlanSummaryResponse::from)
                .toList();
        return PageResponse.of(result.getCurrent(), result.getSize(), result.getTotal(), records);
    }

    @Override
    public TravelPlanDetailResponse getOwned(Long userId, Long planId) {
        TravelPlan plan = requireOwned(userId, planId);
        return TravelPlanDetailResponse.from(plan, readContent(planId, plan.getContentJson()));
    }

    @Override
    public void deleteOwned(Long userId, Long planId) {
        // 条件里必须同时带 user_id：BaseMapper.deleteById 只按主键删除，会绕过数据隔离
        int rows = planMapper.delete(Wrappers.<TravelPlan>lambdaQuery()
                .eq(TravelPlan::getId, planId)
                .eq(TravelPlan::getUserId, userId));
        if (rows == 0) {
            throw new BusinessException(ErrorCode.PLAN_NOT_FOUND);
        }
        log.info("行程已删除: id={}, userId={}", planId, userId);
    }

    private TravelPlan requireOwned(Long userId, Long planId) {
        TravelPlan plan = planMapper.selectOne(Wrappers.<TravelPlan>lambdaQuery()
                .eq(TravelPlan::getId, planId)
                .eq(TravelPlan::getUserId, userId));
        if (plan == null) {
            // 不存在和不是自己的行程都返回 404，避免泄露他人数据是否存在
            throw new BusinessException(ErrorCode.PLAN_NOT_FOUND);
        }
        return plan;
    }

    private String writeContent(TravelRecommend content) {
        try {
            return objectMapper.writeValueAsString(content);
        } catch (JsonProcessingException e) {
            log.error("序列化行程内容失败", e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, e);
        }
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
