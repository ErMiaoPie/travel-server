package ermiao.travelserver.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import ermiao.travelserver.entity.LlmCallLog;
import lombok.Data;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

public interface LlmCallLogMapper extends BaseMapper<LlmCallLog> {

    /**
     * LLM 调用统计汇总（调用次数、成功次数、token 消耗）。
     */
    @Data
    class CallStats {
        private Long callCount;
        private Long successCount;
        private Long promptTokens;
        private Long completionTokens;
    }

    @Select("""
            SELECT COUNT(*) AS call_count,
                   COALESCE(SUM(CASE WHEN success = 1 THEN 1 ELSE 0 END), 0) AS success_count,
                   COALESCE(SUM(prompt_tokens), 0) AS prompt_tokens,
                   COALESCE(SUM(completion_tokens), 0) AS completion_tokens
            FROM llm_call_log
            WHERE created_at >= #{start}
            """)
    CallStats selectStatsSince(@Param("start") LocalDateTime start);

    @Select("""
            SELECT COUNT(*) AS call_count,
                   COALESCE(SUM(CASE WHEN success = 1 THEN 1 ELSE 0 END), 0) AS success_count,
                   COALESCE(SUM(prompt_tokens), 0) AS prompt_tokens,
                   COALESCE(SUM(completion_tokens), 0) AS completion_tokens
            FROM llm_call_log
            """)
    CallStats selectTotalStats();
}
