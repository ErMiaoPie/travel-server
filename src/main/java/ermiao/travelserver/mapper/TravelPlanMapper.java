package ermiao.travelserver.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import ermiao.travelserver.entity.TravelPlan;
import ermiao.travelserver.response.HotCityResponse;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface TravelPlanMapper extends BaseMapper<TravelPlan> {

    /**
     * 按行程生成量统计热门城市（管理端看板），排除已逻辑删除的行程。
     */
    @Select("""
            SELECT city, COUNT(*) AS plan_count
            FROM travel_plan
            WHERE deleted = 0 AND city <> ''
            GROUP BY city
            ORDER BY plan_count DESC, city ASC
            LIMIT #{limit}
            """)
    List<HotCityResponse> selectHotCities(@Param("limit") int limit);
}
