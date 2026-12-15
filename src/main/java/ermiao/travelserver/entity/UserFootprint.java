package ermiao.travelserver.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户足迹打卡（user_footprint）：一个用户对同一城市只保留一条打卡记录。
 */
@Data
@TableName("user_footprint")
public class UserFootprint {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long cityId;

    private LocalDateTime visitedAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
