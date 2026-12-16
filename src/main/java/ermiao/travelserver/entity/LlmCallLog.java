package ermiao.travelserver.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * LLM 调用日志（llm_call_log）：记录每次调用的 token 消耗、耗时与成功状态。
 */
@Data
@TableName("llm_call_log")
public class LlmCallLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** 调用场景：RECOMMEND / CHAT */
    private String scene;

    private String model;

    private Integer promptTokens;

    private Integer completionTokens;

    private Long durationMs;

    /** 是否成功：0 失败，1 成功 */
    private Integer success;

    private String errorMessage;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
