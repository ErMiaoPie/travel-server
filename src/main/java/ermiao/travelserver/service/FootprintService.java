package ermiao.travelserver.service;

import ermiao.travelserver.response.FootprintResponse;

import java.util.List;

/**
 * 用户足迹打卡业务接口。
 */
public interface FootprintService {

    /**
     * 查询当前用户的足迹列表（按打卡时间倒序）。
     */
    List<FootprintResponse> listFootprints(Long userId);

    /**
     * 打卡城市：同一城市重复打卡保持幂等，返回已有记录。
     */
    FootprintResponse checkIn(Long userId, Long cityId);

    /**
     * 取消城市足迹（物理删除）。
     */
    void remove(Long userId, Long cityId);
}
