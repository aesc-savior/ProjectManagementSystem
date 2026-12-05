-- =====================================================================
-- 项目管理系统 · 审批 / 罚款模块 结构修复脚本（幂等，可反复执行）
-- =====================================================================
-- 背景：
--   sql/pm.sql 的 pm_approval 建表语句缺 old_date 列，
--   pm_fine 建表语句缺 due_date 列，而代码依赖这两列：
--     ApprovalDao.list()  -> select ... a.old_date, a.new_date ...
--     ApprovalDao.apply() -> insert ... old_date, new_date ...
--     web/approval/list.jsp -> r.get("old_date")
--     FineDao.list()      -> select ... f.due_date ...
--     FineDao.generate()  -> insert ... due_date ...
--     web/fine/list.jsp   -> r.get("due_date")
--   因此用 pm.sql 重建库之后：
--     /pm/approval?action=list  ->  java.sql.SQLSyntaxErrorException:
--                                   Unknown column 'a.old_date' in 'field list'
--     /pm/fine?action=list      ->  Unknown column 'f.due_date' in 'field list'
--   页面表现为 500 / 打不开。
--
-- 用法（任选其一）：
--   mysql -uroot -p --default-character-set=utf8mb4 pm < sql/upgrade_repair.sql
--   或在 Navicat / DataGrip 里选中 pm 库后整段执行。
--
-- 说明：
--   1) 只补列、只回填空值，不删表、不改已有数据；
--   2) 列已存在时自动跳过，重复执行无副作用；
--   3) 新建库的正确顺序：先跑 sql/pm.sql，再跑本脚本。
-- =====================================================================

USE pm;
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 1) pm_approval.old_date：延期前的原截止日
-- ---------------------------------------------------------------------
SET @has_tbl := (SELECT COUNT(*) FROM information_schema.tables
                 WHERE table_schema = DATABASE() AND table_name = 'pm_approval');
SET @has_col := (SELECT COUNT(*) FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'pm_approval'
                   AND column_name = 'old_date');
SET @sql := IF(@has_tbl = 1 AND @has_col = 0,
  'ALTER TABLE pm_approval ADD COLUMN old_date DATE DEFAULT NULL COMMENT ''延期前原截止日'' AFTER detail',
  'SELECT ''pm_approval.old_date 已存在，跳过'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ---------------------------------------------------------------------
-- 2) pm_fine.due_date：罚款对应的超期截止日
-- ---------------------------------------------------------------------
SET @has_tbl := (SELECT COUNT(*) FROM information_schema.tables
                 WHERE table_schema = DATABASE() AND table_name = 'pm_fine');
SET @has_col := (SELECT COUNT(*) FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'pm_fine'
                   AND column_name = 'due_date');
SET @sql := IF(@has_tbl = 1 AND @has_col = 0,
  'ALTER TABLE pm_fine ADD COLUMN due_date DATE DEFAULT NULL COMMENT ''超期截止日'' AFTER status',
  'SELECT ''pm_fine.due_date 已存在，跳过'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ---------------------------------------------------------------------
-- 3) 回填历史罚款单的 due_date（只填空值，不覆盖已有数据）
-- ---------------------------------------------------------------------
SET @has_col := (SELECT COUNT(*) FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'pm_fine'
                   AND column_name = 'due_date');
SET @sql := IF(@has_col = 1,
  'UPDATE pm_fine f JOIN pm_project p ON p.id = f.project_id
      SET f.due_date = p.end_date
    WHERE f.due_date IS NULL',
  'SELECT ''pm_fine.due_date 不存在，跳过回填'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ---------------------------------------------------------------------
-- 4) 执行结果自检：两列都应为 1
-- ---------------------------------------------------------------------
SELECT 'pm_approval.old_date' AS 检查项, COUNT(*) AS 存在
  FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'pm_approval' AND column_name = 'old_date'
UNION ALL
SELECT 'pm_fine.due_date', COUNT(*)
  FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'pm_fine' AND column_name = 'due_date';
