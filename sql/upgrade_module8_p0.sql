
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


SELECT TABLE_NAME FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pm_todo';
