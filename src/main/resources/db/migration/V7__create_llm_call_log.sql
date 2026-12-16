-- LLM 调用日志表：记录每次调用的 token 消耗、耗时与成功状态
-- 同时作为 Redis 不可用时每日配额的降级计数依据
CREATE TABLE llm_call_log
(
    id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id           BIGINT       NOT NULL COMMENT '调用用户 ID（逻辑关联 sys_user.id）',
    scene             VARCHAR(32)  NOT NULL COMMENT '调用场景：RECOMMEND / CHAT',
    model             VARCHAR(64)  NOT NULL COMMENT '模型名称',
    prompt_tokens     INT          NOT NULL DEFAULT 0 COMMENT '输入 token 估算数',
    completion_tokens INT          NOT NULL DEFAULT 0 COMMENT '输出 token 估算数',
    duration_ms       BIGINT       NOT NULL DEFAULT 0 COMMENT '调用耗时（毫秒）',
    success           TINYINT      NOT NULL DEFAULT 0 COMMENT '是否成功：0 失败，1 成功',
    error_message     VARCHAR(500) DEFAULT NULL COMMENT '失败原因（截断保存）',
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_user_created (user_id, created_at),
    KEY idx_scene_created (scene, created_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT = 'LLM 调用日志表';
