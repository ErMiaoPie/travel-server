package ermiao.travelserver.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import ermiao.travelserver.entity.City;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface CityMapper extends BaseMapper<City> {

    /**
     * 按名称查询城市，包含已逻辑删除的记录（自定义 SQL 不受 @TableLogic 过滤）。
     */
    @Select("SELECT * FROM city WHERE name = #{name} LIMIT 1")
    City selectAnyByName(@Param("name") String name);

    /**
     * 恢复一条已逻辑删除的城市，并用新数据覆盖原有字段。仅当记录仍处于删除状态时才会更新。
     */
    @Update("""
            UPDATE city
            SET name = #{name},
                province = #{province},
                cover_url = #{coverUrl},
                hot = #{hot},
                description = #{description},
                status = #{status},
                deleted = 0
            WHERE id = #{id} AND deleted = 1
            """)
    int restoreDeleted(City city);
}
