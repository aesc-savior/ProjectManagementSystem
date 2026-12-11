-- =====================================================================
-- 项目管理系统 · 增量升级脚本：项目完成度（期中评估）
-- 用途：周报新增「本周累计完成度(%)」，由组长（项目负责人）在周报中填报，
--       系统按该项目最新一周的填报值生成「项目完成度」，不做文本推断。
-- 用法：mysql -uroot -p --default-character-set=utf8mb4 < sql/upgrade_weekly_progress.sql
-- 说明：本脚本可重复执行，列已存在则跳过。
-- =====================================================================

USE pm;
SET NAMES utf8mb4;

-- 幂等加列（MySQL 8.0 不支持 ADD COLUMN IF NOT EXISTS，沿用 pm_v2_weekly.sql 的写法）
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

-- ---------------------------------------------------------------------
-- 一、周报：本周累计完成度
-- ---------------------------------------------------------------------
-- 语义：累计值（0~100），不是本周增量。组长每周上报一次，系统取最新一周的值作为项目完成度。
CALL pm_add_column('pm_weekly', 'progress',
                   'DECIMAL(5,2) DEFAULT NULL COMMENT ''本周累计完成度(%)，0~100，由填报人（组长）提供''');

-- 取“某项目最新一周填报”的查询走 (project_id, status, week_no)，补一个联合索引
DROP PROCEDURE IF EXISTS pm_add_index;
DELIMITER $$
CREATE PROCEDURE pm_add_index(IN tbl VARCHAR(64), IN idx VARCHAR(64), IN cols VARCHAR(255))
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.statistics
                   WHERE table_schema = DATABASE() AND table_name = tbl AND index_name = idx) THEN
        SET @ddl = CONCAT('ALTER TABLE `', tbl, '` ADD INDEX `', idx, '` (', cols, ')');
        PREPARE st FROM @ddl;
        EXECUTE st;
        DEALLOCATE PREPARE st;
    END IF;
END$$
DELIMITER ;

CALL pm_add_index('pm_weekly', 'idx_weekly_progress', '`project_id`, `status`, `week_no`');

DROP PROCEDURE IF EXISTS pm_add_index;
DROP PROCEDURE IF EXISTS pm_add_column;

-- ---------------------------------------------------------------------
-- 二、可选：为演示数据补一个起始值（仅在自建演示库执行，正式库请勿直接跑）
-- ---------------------------------------------------------------------
-- UPDATE pm_weekly w JOIN pm_project p ON p.id = w.project_id
--    SET w.progress = CASE
--        WHEN p.status = 'DONE'     THEN 100
--        WHEN p.status = 'ARCHIVED' THEN 100
--        WHEN p.status = 'PAUSED'   THEN 35
--        ELSE 60 END
--  WHERE w.progress IS NULL;
