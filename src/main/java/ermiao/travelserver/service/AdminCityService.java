package ermiao.travelserver.service;

import ermiao.travelserver.request.CitySaveRequest;
import ermiao.travelserver.response.AdminCityResponse;
import ermiao.travelserver.response.PageResponse;

/**
 * 管理端城市管理：分页查询（含停用城市）与增删改，变更后清理城市缓存。
 */
public interface AdminCityService {

    PageResponse<AdminCityResponse> pageCities(Long operatorId, long page, long size,
                                               String keyword, String status);

    AdminCityResponse createCity(Long operatorId, CitySaveRequest request);

    AdminCityResponse updateCity(Long operatorId, Long cityId, CitySaveRequest request);

    void deleteCity(Long operatorId, Long cityId);
}
