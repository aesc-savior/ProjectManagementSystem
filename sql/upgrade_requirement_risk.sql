-- =====================================================================
-- 增量脚本：9 需求管理（PM-168~177） + 11 问题与风险（PM-188~197）
-- 可重复执行
-- 执行：mysql ... pm < sql/upgrade_requirement_risk.sql
-- =====================================================================

USE pm;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS pm_requirement (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  req_no        VARCHAR(32)   NOT NULL,
  project_id    BIGINT        NOT NULL,
  title         VARCHAR(200)  NOT NULL,
  description   VARCHAR(2000) DEFAULT NULL,
  acceptance    VARCHAR(2000) DEFAULT NULL,
  priority      VARCHAR(8)    NOT NULL DEFAULT 'MID',
  status        VARCHAR(16)   NOT NULL DEFAULT 'DRAFT',
  proposer      VARCHAR(64)   DEFAULT NULL,
  propose_date  DATE          DEFAULT NULL,
  create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time   DATETIME      DEFAULT NULL,
  del_flag      TINYINT       NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_req_no (req_no),
  KEY idx_req_project (project_id),
  KEY idx_req_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='需求条目';

CREATE TABLE IF NOT EXISTS pm_requirement_change (
  id              BIGINT        NOT NULL AUTO_INCREMENT,
  requirement_id  BIGINT        NOT NULL,
  action          VARCHAR(16)   NOT NULL,
  field_name      VARCHAR(64)   DEFAULT NULL,
  old_value       VARCHAR(1000) DEFAULT NULL,
  new_value       VARCHAR(1000) DEFAULT NULL,
  operator        VARCHAR(64)   DEFAULT NULL,
  create_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_req_change (requirement_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='需求变更记录';

CREATE TABLE IF NOT EXISTS pm_risk (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  risk_no       VARCHAR(32)   NOT NULL,
  project_id    BIGINT        NOT NULL,
  title         VARCHAR(200)  NOT NULL,
  description   VARCHAR(2000) DEFAULT NULL,
  probability   INT           NOT NULL DEFAULT 3,
  impact        INT           NOT NULL DEFAULT 3,
  risk_level    VARCHAR(8)    NOT NULL DEFAULT 'MID',
  owner_id      BIGINT        DEFAULT NULL,
  owner         VARCHAR(64)   DEFAULT NULL,
  measure       VARCHAR(2000) DEFAULT NULL,
  status        VARCHAR(16)   NOT NULL DEFAULT 'OPEN',
  close_time    DATETIME      DEFAULT NULL,
  create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time   DATETIME      DEFAULT NULL,
  del_flag      TINYINT       NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_risk_no (risk_no),
  KEY idx_risk_project (project_id),
  KEY idx_risk_level (risk_level)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='风险登记册';

CREATE TABLE IF NOT EXISTS pm_risk_track (
  id           BIGINT        NOT NULL AUTO_INCREMENT,
  risk_id      BIGINT        NOT NULL,
  content      VARCHAR(1000) DEFAULT NULL,
  operator     VARCHAR(64)   DEFAULT NULL,
  create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_risk_track (risk_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='风险跟踪记录';

-- 演示数据（表为空时才插入）
INSERT INTO pm_requirement (req_no, project_id, title, description, acceptance, priority, status,
                            proposer, propose_date, create_time)
SELECT 'RQ-2026-0001', p.id, '首页信息架构改版', '重构首页栏目与导航信息层级', '走查 3 类终端首页，栏目跳转正确',
       'HIGH', 'APPROVED', '张项目经理', CURDATE(), NOW()
FROM pm_project p WHERE p.project_no='PM-2026-0001'
  AND NOT EXISTS (SELECT 1 FROM pm_requirement);

INSERT INTO pm_requirement (req_no, project_id, title, description, acceptance, priority, status,
                            proposer, propose_date, create_time)
SELECT 'RQ-2026-0002', p.id, '移动端适配 768 屏', '平板横屏下卡片栅格自适应', '768px 宽度下无横向滚动条',
       'MID', 'REVIEWING', '李四', CURDATE(), NOW()
FROM pm_project p WHERE p.project_no='PM-2026-0001'
  AND NOT EXISTS (SELECT 1 FROM pm_requirement WHERE req_no='RQ-2026-0002');

INSERT INTO pm_requirement (req_no, project_id, title, description, acceptance, priority, status,
                            proposer, propose_date, create_time)
SELECT 'RQ-2026-0003', p.id, '机房温控巡检报表', '按日输出机房温湿度巡检报表', '支持导出 Excel 并保留 90 天',
       'LOW', 'REVOKED', '张项目经理', DATE_SUB(CURDATE(), INTERVAL 10 DAY), NOW()
FROM pm_project p WHERE p.project_no='PM-2026-0002'
  AND NOT EXISTS (SELECT 1 FROM pm_requirement WHERE req_no='RQ-2026-0003');

INSERT INTO pm_requirement_change (requirement_id, action, field_name, old_value, new_value, operator, create_time)
SELECT r.id, 'CREATE', NULL, NULL, r.title, r.proposer, r.create_time
FROM pm_requirement r
WHERE NOT EXISTS (SELECT 1 FROM pm_requirement_change c WHERE c.requirement_id=r.id AND c.action='CREATE');

INSERT INTO pm_risk (risk_no, project_id, title, description, probability, impact, risk_level,
                     owner_id, owner, measure, status, create_time)
SELECT 'RS-2026-0001', p.id, '供应商交付延期', '核心设备采购周期较原计划延长', 4, 4, 'HIGH',
       u.id, u.user_name, '提前锁定备选供应商，每周跟踪交付里程碑', 'OPEN', NOW()
FROM pm_project p, pm_user u
WHERE p.project_no='PM-2026-0001' AND u.login_id='member'
  AND NOT EXISTS (SELECT 1 FROM pm_risk);

INSERT INTO pm_risk (risk_no, project_id, title, description, probability, impact, risk_level,
                     owner_id, owner, measure, status, create_time)
SELECT 'RS-2026-0002', p.id, '机房配电容量不足', '新增设备后配电余量不足', 3, 4, 'HIGH',
       u.id, u.user_name, '施工前完成配电扩容评审', 'TRACKING', NOW()
FROM pm_project p, pm_user u
WHERE p.project_no='PM-2026-0002' AND u.login_id='pm'
  AND NOT EXISTS (SELECT 1 FROM pm_risk WHERE risk_no='RS-2026-0002');

INSERT INTO pm_risk (risk_no, project_id, title, description, probability, impact, risk_level,
                     owner_id, owner, measure, status, create_time)
SELECT 'RS-2025-0001', p.id, '需求边界蔓延', '客户不断新增非本期范围需求', 2, 3, 'LOW',
       u.id, u.user_name, '走变更申请流程，超出范围另行立项', 'CLOSED', DATE_SUB(NOW(), INTERVAL 120 DAY)
FROM pm_project p, pm_user u
WHERE p.project_no='PM-2026-0001' AND u.login_id='viewer'
  AND NOT EXISTS (SELECT 1 FROM pm_risk WHERE risk_no='RS-2025-0001');

INSERT INTO pm_risk_track (risk_id, content, operator, create_time)
SELECT r.id, '登记风险并明确责任人', r.owner, r.create_time
FROM pm_risk r
WHERE NOT EXISTS (SELECT 1 FROM pm_risk_track t WHERE t.risk_id=r.id);

SELECT TABLE_NAME FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = DATABASE()
   AND TABLE_NAME IN ('pm_requirement', 'pm_requirement_change', 'pm_risk', 'pm_risk_track');
