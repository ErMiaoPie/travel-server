-- 聊天会话表
CREATE TABLE chat_session
(
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id    BIGINT       NOT NULL COMMENT '所属用户 ID（逻辑关联 sys_user.id）',
    title      VARCHAR(100) NOT NULL DEFAULT '' COMMENT '会话标题',
    deleted    TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常，1 删除',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                            ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY        idx_user_updated (user_id, updated_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT = '聊天会话表';

-- 聊天消息表
CREATE TABLE chat_message
(
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    session_id  BIGINT      NOT NULL COMMENT '所属会话 ID（逻辑关联 chat_session.id）',
    role        VARCHAR(20) NOT NULL COMMENT '角色：USER / ASSISTANT / SYSTEM',
    content     TEXT        NOT NULL COMMENT '聊天内容',
    token_count INT         NOT NULL DEFAULT 0 COMMENT 'token 数量',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY         idx_session_id (session_id, id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT = '聊天消息表';
