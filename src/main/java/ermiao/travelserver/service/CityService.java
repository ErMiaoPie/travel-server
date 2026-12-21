package ermiao.travelserver.service;

import ermiao.travelserver.response.CityResponse;

import java.util.List;

/**
 * 城市基础数据业务接口。
 */
public interface CityService {

    /**
     * 查询所有启用中的城市（按 ID 升序）。
     */
    List<CityResponse> listCities();

    /**
     * 查询启用中的热门城市（按 ID 升序）。
     */
    List<CityResponse> listHotCities();

    /**
     * 清除城市列表 / 热门城市缓存（管理端增删改后调用）。
     */
    void evictCache();
}
