-- PM-049/053/054/055 增量脚本：公告附件、阅读记录、推送记录
-- 在已有库上执行一次即可（字段/表不存在时才需要）；新建库由 pm.sql 直接包含

ALTER TABLE pm_notice ADD COLUMN attach_name VARCHAR(255) DEFAULT NULL COMMENT '附件原始文件名';
ALTER TABLE pm_notice ADD COLUMN attach_path VARCHAR(255) DEFAULT NULL COMMENT '附件相对路径';

CREATE TABLE IF NOT EXISTS pm_notice_view (
                                              id        BIGINT   NOT NULL AUTO_INCREMENT,
                                              notice_id BIGINT   NOT NULL,
                                              user_id   BIGINT   NOT NULL,
                                              view_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                              PRIMARY KEY (id),
                                              UNIQUE KEY uk_notice_view (notice_id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公告阅读记录';

CREATE TABLE IF NOT EXISTS pm_notice_push (
                                              id          BIGINT       NOT NULL AUTO_INCREMENT,
                                              notice_id   BIGINT       NOT NULL,
                                              user_id     BIGINT       NOT NULL,
                                              user_name   VARCHAR(64)  DEFAULT NULL,
                                              channel     VARCHAR(16)  NOT NULL DEFAULT 'MP' COMMENT 'MP=小程序订阅消息',
                                              status      VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'SENT/FAILED',
                                              detail      VARCHAR(255) DEFAULT NULL,
                                              retry_count INT          NOT NULL DEFAULT 0,
                                              push_time   DATETIME     DEFAULT NULL,
                                              PRIMARY KEY (id),
                                              UNIQUE KEY uk_notice_push (notice_id, user_id),
                                              KEY idx_push_status (notice_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公告推送记录';
