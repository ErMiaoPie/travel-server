-- 用户足迹打卡表
CREATE TABLE user_footprint
(
    id         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id    BIGINT   NOT NULL COMMENT '所属用户 ID（逻辑关联 sys_user.id）',
    city_id    BIGINT   NOT NULL COMMENT '城市 ID（逻辑关联 city.id）',
    visited_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '打卡时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
               ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_city (user_id, city_id),
    KEY idx_user_visited (user_id, visited_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT = '用户足迹打卡表';
