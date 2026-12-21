package ermiao.travelserver.service;

import ermiao.travelserver.response.DashboardResponse;

/**
 * 管理端数据看板：用户 / 行程 / LLM 调用与 token 消耗统计。
 */
public interface AdminDashboardService {

    DashboardResponse getDashboard(Long operatorId);
}
