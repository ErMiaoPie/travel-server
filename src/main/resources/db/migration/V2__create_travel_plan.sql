-- 旅行行程表
-- content_json 整存 LLM 生成的结构化结果；后续如需按天统计/查询，再拆 travel_plan_day 规范化
CREATE TABLE travel_plan (
    id           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id      BIGINT        NOT NULL                COMMENT '所属用户 ID（逻辑关联 sys_user.id）',
    city         VARCHAR(50)   NOT NULL                COMMENT '目的地城市',
    days         INT           NOT NULL                COMMENT '旅行天数',
    budget       DECIMAL(10,2) NOT NULL                COMMENT '总预算（元）',
    title        VARCHAR(100)  NOT NULL DEFAULT ''     COMMENT '行程标题',
    content_json JSON          NOT NULL                COMMENT '行程内容（TravelRecommend 结构）',
    status       VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE 正常 / ARCHIVED 归档',
    deleted      TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常，1 删除',
    created_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP
                               ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_user_created (user_id, created_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT = '旅行行程表';
