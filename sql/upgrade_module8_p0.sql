-- =====================================================================
-- 模块八 P0 补丁：PM-078 待办事项
-- 只新增一张表，不改动任何已有表。可重复执行。
-- （PM-073 评论 / PM-074 @提及 / PM-076 消息中心 已由站内提醒模块提供，
--   本补丁复用 pm_remind 作为通知通道，不再新建消息表）
-- 执行：
--   Get-Content -Raw -Encoding UTF8 sql\upgrade_module8_p0.sql |
--     & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" --user=root `
--       --password=你的口令 --host=127.0.0.1 --port=3366 --default-character-set=utf8mb4 pm
-- =====================================================================

USE pm;

CREATE TABLE IF NOT EXISTS pm_todo (
  id             BIGINT        NOT NULL AUTO_INCREMENT,
  title          VARCHAR(255)  NOT NULL COMMENT '待办标题',
  content        VARCHAR(1000) DEFAULT NULL,
  project_id     BIGINT        DEFAULT NULL COMMENT '关联项目，可空',
  task_id        BIGINT        DEFAULT NULL COMMENT '关联任务，可空',
  from_user_id   BIGINT        NOT NULL COMMENT '下发人',
  from_user_name VARCHAR(64)   DEFAULT NULL,
  to_user_id     BIGINT        NOT NULL COMMENT '接收人',
  due_date       DATE          DEFAULT NULL COMMENT '要求完成日期',
  status         VARCHAR(16)   NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/DONE',
  finish_time    DATETIME      DEFAULT NULL COMMENT '完成时间',
  create_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  del_flag       TINYINT       NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_to (to_user_id, status),
  KEY idx_from (from_user_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='待办事项';

-- 自检
SELECT TABLE_NAME FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pm_todo';
