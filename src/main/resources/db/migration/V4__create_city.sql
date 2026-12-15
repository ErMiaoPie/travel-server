-- 城市基础数据表
CREATE TABLE city
(
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    name        VARCHAR(50)  NOT NULL COMMENT '城市名称',
    province    VARCHAR(50)  NOT NULL DEFAULT '' COMMENT '所属省份',
    cover_url   VARCHAR(500) DEFAULT NULL COMMENT '封面图 URL',
    hot         TINYINT      NOT NULL DEFAULT 0 COMMENT '是否热门：0 否，1 是',
    description VARCHAR(500) NOT NULL DEFAULT '' COMMENT '城市简介',
    status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE 启用 / DISABLED 停用',
    deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常，1 删除',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                             ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_name (name),
    KEY idx_status_hot (status, hot)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT = '城市表';
