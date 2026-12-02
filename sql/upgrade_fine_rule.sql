-- ============================================================
-- PM-084 罚款单价可配置
--
-- 背景：单价原来写死在 FineDao.PER_DAY = 100，改价要改代码重新编译。
-- 本脚本新建一张单行配置表，代码读不到配置时仍回落到 100，向后兼容。
--
-- 执行：mysql -uroot -p --default-character-set=utf8mb4 pm < upgrade_fine_rule.sql
-- 幂等：重复执行不会报错、不会覆盖已改过的单价。
-- ============================================================
USE pm;

CREATE TABLE IF NOT EXISTS pm_fine_rule (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键，固定用 1',
  per_day     INT          NOT NULL DEFAULT 100 COMMENT '超期每天罚款金额（元）',
  remark      VARCHAR(255) DEFAULT NULL COMMENT '改价说明',
  update_by   VARCHAR(64)  DEFAULT NULL COMMENT '最后修改人',
  update_time DATETIME     DEFAULT NULL COMMENT '最后修改时间',
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='罚款规则（单行配置）';

-- 初始行：只在不存在时插入，重复执行不会把用户改过的单价冲回 100
INSERT INTO pm_fine_rule (id, per_day, remark, update_by, update_time)
SELECT 1, 100, '系统默认单价', 'system', NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM pm_fine_rule WHERE id = 1);

-- ---------- 自检 ----------
SELECT 'pm_fine_rule' AS item, COUNT(*) AS cnt
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pm_fine_rule'
UNION ALL
SELECT 'rule_row(id=1)', COUNT(*)
FROM pm_fine_rule WHERE id = 1;

-- 期望结果：两项 cnt 都为 1
SELECT id, per_day, remark, update_by, update_time FROM pm_fine_rule;
