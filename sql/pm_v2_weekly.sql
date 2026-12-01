-- =====================================================================
-- 项目管理系统 · 增量升级脚本（V1 → V2）
-- 用途：在已有数据的 pm 库上启用「三、项目周报管理」增强，不实现资产与合同
-- 用法：mysql -uroot -p --default-character-set=utf8mb4 < sql/pm_v2_weekly.sql
-- 说明：新建库直接用 pm.sql。
--     本脚本可重复执行：加列前先查 information_schema，列已存在就跳过，
--     不会因为 “Duplicate column name” 中途中断而漏掉后面的建表 / 补列。
-- =====================================================================

USE pm;
SET NAMES utf8mb4;

-- 幂等加列：MySQL 8.0 不支持 ADD COLUMN IF NOT EXISTS，用存储过程绕开
DROP PROCEDURE IF EXISTS pm_add_column;
DELIMITER $$
CREATE PROCEDURE pm_add_column(IN tbl VARCHAR(64), IN col VARCHAR(64), IN ddl VARCHAR(512))
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_schema = DATABASE() AND table_name = tbl AND column_name = col) THEN
        SET @ddl = CONCAT('ALTER TABLE `', tbl, '` ADD COLUMN `', col, '` ', ddl);
        PREPARE st FROM @ddl;
        EXECUTE st;
        DEALLOCATE PREPARE st;
    END IF;
END$$
DELIMITER ;

-- 一、周报表补齐：附件、审核人、审核时间、撤回时间
-- ---------------------------------------------------------------------
CALL pm_add_column('pm_weekly', 'reviewer',      'VARCHAR(64)  DEFAULT NULL COMMENT ''审核人''');
CALL pm_add_column('pm_weekly', 'review_time',   'DATETIME     DEFAULT NULL');
CALL pm_add_column('pm_weekly', 'attach_name',   'VARCHAR(255) DEFAULT NULL COMMENT ''附件原始文件名''');
CALL pm_add_column('pm_weekly', 'attach_path',   'VARCHAR(500) DEFAULT NULL COMMENT ''附件存储相对路径''');
CALL pm_add_column('pm_weekly', 'attach_size',   'BIGINT       NOT NULL DEFAULT 0');
CALL pm_add_column('pm_weekly', 'withdraw_time', 'DATETIME     DEFAULT NULL COMMENT ''最近一次撤回时间''');

-- 审核评语放宽到 500 字（可重复执行）
ALTER TABLE pm_weekly MODIFY COLUMN review VARCHAR(500) DEFAULT NULL COMMENT '审核评语（退回时必填理由）';

-- ---------------------------------------------------------------------
-- 二、站内提醒（周报催交）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS pm_remind (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  user_id     BIGINT       NOT NULL,
  user_name   VARCHAR(64)  DEFAULT NULL,
  type        VARCHAR(16)  NOT NULL COMMENT 'WEEKLY',
  title       VARCHAR(128) NOT NULL,
  content     VARCHAR(500) DEFAULT NULL,
  target_url  VARCHAR(255) DEFAULT NULL,
  read_flag   TINYINT      NOT NULL DEFAULT 0,
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  wechat_status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'SENT/SKIPPED/FAILED',
  wechat_detail VARCHAR(255) DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_remind_user (user_id, read_flag),
  KEY idx_remind_type (type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内提醒';

-- 旧版本升级脚本建过 pm_remind 的库：补微信回写字段（列已存在则跳过）
CALL pm_add_column('pm_remind', 'wechat_status',
                   'VARCHAR(16) NOT NULL DEFAULT ''PENDING'' COMMENT ''SENT/SKIPPED/FAILED''');
CALL pm_add_column('pm_remind', 'wechat_detail', 'VARCHAR(255) DEFAULT NULL');

DROP PROCEDURE IF EXISTS pm_add_column;
