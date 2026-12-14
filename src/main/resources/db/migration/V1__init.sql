-- 系统用户表
-- password 存储 BCrypt 密文（60 字符），字段预留到 100
CREATE TABLE sys_user (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username    VARCHAR(50)  NOT NULL                COMMENT '登录名',
    password    VARCHAR(100) NOT NULL                COMMENT 'BCrypt 密文',
    nickname    VARCHAR(50)  DEFAULT NULL            COMMENT '昵称',
    avatar_url  VARCHAR(500) DEFAULT NULL            COMMENT '头像 URL',
    role        VARCHAR(20)  NOT NULL DEFAULT 'USER'   COMMENT '角色：USER / ADMIN',
    status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE / DISABLED',
    deleted     TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常，1 删除',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                              ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT = '系统用户表';
