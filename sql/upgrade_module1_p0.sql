

USE pm;

-- PM-004：删除人 / 删除时间 / 归档前状态
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pm_project' AND COLUMN_NAME = 'del_by');
SET @s := IF(@c = 0,
             'ALTER TABLE pm_project ADD COLUMN del_by BIGINT DEFAULT NULL COMMENT ''删除人''',
             'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pm_project' AND COLUMN_NAME = 'del_time');
SET @s := IF(@c = 0,
             'ALTER TABLE pm_project ADD COLUMN del_time DATETIME DEFAULT NULL COMMENT ''删除时间''',
             'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pm_project' AND COLUMN_NAME = 'status_before_archive');
SET @s := IF(@c = 0,
             'ALTER TABLE pm_project ADD COLUMN status_before_archive VARCHAR(16) DEFAULT NULL COMMENT ''归档前状态，恢复用''',
             'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- PM-005：状态变更记录
CREATE TABLE IF NOT EXISTS pm_project_status_log (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  project_id   BIGINT       NOT NULL,
  from_status  VARCHAR(16)  DEFAULT NULL,
  to_status    VARCHAR(16)  NOT NULL,
  reason       VARCHAR(500) DEFAULT NULL,
  operator_id  BIGINT       DEFAULT NULL,
  operator     VARCHAR(64)  DEFAULT NULL,
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_project (project_id),
  KEY idx_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='项目状态变更记录';

-- 自检
SELECT COLUMN_NAME FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pm_project'
   AND COLUMN_NAME IN ('del_by', 'del_time', 'status_before_archive');

SELECT TABLE_NAME FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pm_project_status_log';
