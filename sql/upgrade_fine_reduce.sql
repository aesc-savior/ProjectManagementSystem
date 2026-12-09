-- =====================================================================
-- PM-087 罚款减免 / 申诉 · 增量升级脚本（幂等，可反复执行）
-- =====================================================================
-- 背景：
--   pm_fine 原来只有 金额 + 状态（UNPAID/PAID），罚了就只能全额缴，
--   现实里需要「申请减免 → 审批 → 按减免后金额缴纳」的闭环。
--
-- 新增三列：
--   reduce_amount  已生效的减免金额（缴纳时按 amount - reduce_amount 算应缴）
--   reduce_apply   申请中的减免金额（审批通过后挪到 reduce_amount，驳回清零）
--   reduce_time    减免生效时间
--
-- 用法：
--   mysql -uroot -p --default-character-set=utf8mb4 pm < sql/upgrade_fine_reduce.sql
--   新建库请直接跑最新的 sql/pm.sql（已包含这三列），再跑本脚本也无害。
-- =====================================================================

USE pm;
SET NAMES utf8mb4;

-- 1) reduce_amount
SET @has_tbl := (SELECT COUNT(*) FROM information_schema.tables
                 WHERE table_schema = DATABASE() AND table_name = 'pm_fine');
SET @has_col := (SELECT COUNT(*) FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'pm_fine'
                   AND column_name = 'reduce_amount');
SET @sql := IF(@has_tbl = 1 AND @has_col = 0,
  'ALTER TABLE pm_fine ADD COLUMN reduce_amount DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT ''已减免金额'' AFTER status',
  'SELECT ''pm_fine.reduce_amount 已存在，跳过'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 2) reduce_apply
SET @has_col := (SELECT COUNT(*) FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'pm_fine'
                   AND column_name = 'reduce_apply');
SET @sql := IF(@has_col = 0,
  'ALTER TABLE pm_fine ADD COLUMN reduce_apply DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT ''申请中的减免金额'' AFTER reduce_amount',
  'SELECT ''pm_fine.reduce_apply 已存在，跳过'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 3) reduce_time
SET @has_col := (SELECT COUNT(*) FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'pm_fine'
                   AND column_name = 'reduce_time');
SET @sql := IF(@has_col = 0,
  'ALTER TABLE pm_fine ADD COLUMN reduce_time DATETIME DEFAULT NULL COMMENT ''减免生效时间'' AFTER reduce_apply',
  'SELECT ''pm_fine.reduce_time 已存在，跳过'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 自检：三列都应为 1
SELECT 'pm_fine.reduce_amount' AS 检查项, COUNT(*) AS 存在
  FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'pm_fine' AND column_name = 'reduce_amount'
UNION ALL
SELECT 'pm_fine.reduce_apply', COUNT(*)
  FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'pm_fine' AND column_name = 'reduce_apply'
UNION ALL
SELECT 'pm_fine.reduce_time', COUNT(*)
  FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'pm_fine' AND column_name = 'reduce_time';
