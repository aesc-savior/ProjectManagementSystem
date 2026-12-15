-- =====================================================================
-- PM-007 项目自定义标签
-- 可重复执行
-- =====================================================================

USE pm;

CREATE TABLE IF NOT EXISTS pm_tag (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  name        VARCHAR(64) NOT NULL,
  create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tag_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='项目标签';

CREATE TABLE IF NOT EXISTS pm_project_tag (
  id         BIGINT NOT NULL AUTO_INCREMENT,
  project_id BIGINT NOT NULL,
  tag_id     BIGINT NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_project_tag (project_id, tag_id),
  KEY idx_tag (tag_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='项目-标签关联';

SELECT TABLE_NAME FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME IN ('pm_tag', 'pm_project_tag');
