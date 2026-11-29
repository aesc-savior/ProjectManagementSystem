-- =====================================================================
-- 项目管理系统 · 增量升级脚本（资产与合同管理）
-- 用途：在已有数据的 pm 库上启用「资产台账 / 领用归还 / 库存预警」与
--       「合同台账 / 付款计划 / 合同变更 / 到期提醒」，不删除既有业务数据。
-- 用法：mysql -uroot -p --default-character-set=utf8mb4 < sql/upgrade_asset_contract.sql
-- 说明：
--   1) 所有建表均带 IF NOT EXISTS，演示数据按业务编号去重，可重复执行；
--   2) 本脚本只新增资产与合同相关表，周报增强字段与 pm_remind 已由
--      sql/pm.sql 提供，无需在此重复执行；
--   3) 表结构沿用 pm_ 前缀与 id / create_time / creator / del_flag 约定。
-- =====================================================================

USE pm;
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 一、资产台账与领用流水（PM-063～067）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS pm_asset (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  asset_no      VARCHAR(32)   NOT NULL COMMENT '资产编号，全局唯一',
  name          VARCHAR(128)  NOT NULL COMMENT '资产名称',
  category      VARCHAR(16)   NOT NULL DEFAULT 'DEVICE' COMMENT 'DEVICE设备/MATERIAL材料/TOOL工具',
  spec          VARCHAR(128)  DEFAULT NULL COMMENT '规格型号',
  unit          VARCHAR(16)   NOT NULL DEFAULT '台',
  quantity      INT           NOT NULL DEFAULT 0 COMMENT '入库总量',
  available_qty INT           NOT NULL DEFAULT 0 COMMENT '在库数量',
  lent_qty      INT           NOT NULL DEFAULT 0 COMMENT '借出数量',
  status        VARCHAR(16)   NOT NULL DEFAULT 'IDLE' COMMENT 'IDLE闲置/IN_USE在用/REPAIR维修/SCRAP报废',
  threshold     INT           NOT NULL DEFAULT 0 COMMENT '库存预警阈值',
  location      VARCHAR(128)  DEFAULT NULL,
  keeper        VARCHAR(64)   DEFAULT NULL,
  project_id    BIGINT        NOT NULL DEFAULT 0,
  price         DECIMAL(12,2) NOT NULL DEFAULT 0,
  purchase_date DATE          DEFAULT NULL,
  remark        VARCHAR(500)  DEFAULT NULL,
  create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  creator       VARCHAR(64)   DEFAULT NULL,
  del_flag      TINYINT       NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_asset_no (asset_no),
  KEY idx_asset_status (status),
  KEY idx_asset_project (project_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资产台账';

CREATE TABLE IF NOT EXISTS pm_asset_record (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  asset_id    BIGINT       NOT NULL,
  user_id     BIGINT       NOT NULL,
  user_name   VARCHAR(64)  DEFAULT NULL,
  project_id  BIGINT       NOT NULL DEFAULT 0,
  qty         INT          NOT NULL DEFAULT 1,
  action      VARCHAR(16)  NOT NULL DEFAULT 'BORROW' COMMENT 'BORROW/RETURN/STATUS',
  status      VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/IN_USE/REJECTED/RETURNED/DONE',
  from_status VARCHAR(16)  DEFAULT NULL,
  to_status   VARCHAR(16)  DEFAULT NULL,
  apply_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  approver    VARCHAR(64)  DEFAULT NULL,
  approve_time DATETIME    DEFAULT NULL,
  return_time DATETIME     DEFAULT NULL,
  remark      VARCHAR(300) DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_rec_asset (asset_id),
  KEY idx_rec_user (user_id),
  KEY idx_rec_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资产领用归还流水';

-- ---------------------------------------------------------------------
-- 二、合同台账、付款、变更（PM-068～072）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS pm_contract (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  contract_no   VARCHAR(32)   NOT NULL COMMENT '合同编号，全局唯一',
  name          VARCHAR(128)  NOT NULL,
  contract_type VARCHAR(16)   NOT NULL DEFAULT 'PURCHASE' COMMENT 'PURCHASE/SERVICE/OUTSOURCE/OTHER',
  party_b       VARCHAR(128)  NOT NULL COMMENT '对方单位',
  amount        DECIMAL(12,2) NOT NULL DEFAULT 0,
  paid_amount   DECIMAL(12,2) NOT NULL DEFAULT 0,
  sign_date     DATE          DEFAULT NULL,
  start_date    DATE          DEFAULT NULL,
  end_date      DATE          DEFAULT NULL,
  project_id    BIGINT        NOT NULL DEFAULT 0,
  owner_id      BIGINT        NOT NULL DEFAULT 0,
  owner_name    VARCHAR(64)   DEFAULT NULL,
  status        VARCHAR(16)   NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/ACTIVE/CHANGED/ARCHIVED/VOID',
  version       INT           NOT NULL DEFAULT 1,
  file_name     VARCHAR(255)  DEFAULT NULL,
  remark        VARCHAR(500)  DEFAULT NULL,
  create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  creator       VARCHAR(64)   DEFAULT NULL,
  del_flag      TINYINT       NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_contract_no (contract_no),
  KEY idx_ct_status (status),
  KEY idx_ct_end (end_date),
  KEY idx_ct_project (project_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='合同台账';

CREATE TABLE IF NOT EXISTS pm_contract_pay (
  id          BIGINT        NOT NULL AUTO_INCREMENT,
  contract_id BIGINT        NOT NULL,
  seq_no      INT           NOT NULL DEFAULT 1,
  amount      DECIMAL(12,2) NOT NULL DEFAULT 0,
  plan_date   DATE          DEFAULT NULL,
  pay_date    DATE          DEFAULT NULL,
  status      VARCHAR(16)   NOT NULL DEFAULT 'PLAN' COMMENT 'PLAN/PAID',
  method      VARCHAR(32)   DEFAULT NULL,
  remark      VARCHAR(300)  DEFAULT NULL,
  operator    VARCHAR(64)   DEFAULT NULL,
  create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_pay_contract (contract_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='合同付款计划与记录';

CREATE TABLE IF NOT EXISTS pm_contract_change (
  id           BIGINT        NOT NULL AUTO_INCREMENT,
  contract_id  BIGINT        NOT NULL,
  version      INT           NOT NULL DEFAULT 1,
  old_amount   DECIMAL(12,2) NOT NULL DEFAULT 0,
  new_amount   DECIMAL(12,2) NOT NULL DEFAULT 0,
  old_end_date DATE          DEFAULT NULL,
  new_end_date DATE          DEFAULT NULL,
  reason       VARCHAR(500)  DEFAULT NULL,
  operator     VARCHAR(64)   DEFAULT NULL,
  create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_chg_contract (contract_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='合同变更记录';

-- ---------------------------------------------------------------------
-- 三、演示数据（按业务编号去重，可在已有库上安全重跑）
-- ---------------------------------------------------------------------
INSERT INTO pm_asset (asset_no, name, category, spec, unit, quantity, available_qty, lent_qty, status, threshold, location, keeper, project_id, price, purchase_date, remark, creator)
SELECT 'AST-2026-0001', '开发用笔记本', 'DEVICE', 'ThinkPad T14 / i7 / 32G', '台', 12, 3, 9, 'IN_USE', 2,
       'A 座 3 层器材室', '张项目经理', 1, 9800.00, '2026-03-12', '研发同事长期借用', '系统管理员'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM pm_asset WHERE asset_no='AST-2026-0001');

INSERT INTO pm_asset (asset_no, name, category, spec, unit, quantity, available_qty, lent_qty, status, threshold, location, keeper, project_id, price, purchase_date, remark, creator)
SELECT 'AST-2026-0002', '投影仪', 'DEVICE', '爱普生 CB-X06', '台', 4, 1, 2, 'IN_USE', 1,
       'A 座 2 层会议区', '系统管理员', 0, 3200.00, '2026-01-20', '会议与培训共用，1 台维修中', '系统管理员'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM pm_asset WHERE asset_no='AST-2026-0002');

INSERT INTO pm_asset (asset_no, name, category, spec, unit, quantity, available_qty, lent_qty, status, threshold, location, keeper, project_id, price, purchase_date, remark, creator)
SELECT 'AST-2026-0003', 'A4 打印纸', 'MATERIAL', '70g / 500 张每包', '包', 60, 8, 0, 'IDLE', 10,
       'B 座 1 层仓库', '王五', 0, 22.00, '2026-10-08', '在库低于阈值需补货', '系统管理员'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM pm_asset WHERE asset_no='AST-2026-0003');

INSERT INTO pm_asset (asset_no, name, category, spec, unit, quantity, available_qty, lent_qty, status, threshold, location, keeper, project_id, price, purchase_date, remark, creator)
SELECT 'AST-2026-0004', '网线测试仪', 'TOOL', 'FLUKE MS2-100', '台', 2, 2, 0, 'IDLE', 1,
       'A 座 3 层工具柜', '李四', 2, 2600.00, '2026-05-15', '机房验收专用', '系统管理员'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM pm_asset WHERE asset_no='AST-2026-0004');

INSERT INTO pm_asset (asset_no, name, category, spec, unit, quantity, available_qty, lent_qty, status, threshold, location, keeper, project_id, price, purchase_date, remark, creator)
SELECT 'AST-2026-0005', '旧显示器', 'DEVICE', 'Dell U2412M / 24 寸', '台', 6, 0, 0, 'SCRAP', 0,
       'B 座 1 层待处置区', '系统管理员', 0, 0.00, '2018-06-01', '屏幕老化，待报废处置', '系统管理员'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM pm_asset WHERE asset_no='AST-2026-0005');

-- 资产 1 的演示领用记录（以资产编号定位，避免依赖自增 id）
INSERT INTO pm_asset_record (asset_id, user_id, user_name, project_id, qty, action, status, apply_time, approver, approve_time, return_time, remark)
SELECT a.id, 3, '李四', 1, 1, 'BORROW', 'IN_USE', '2026-11-02 09:10:00', '系统管理员', '2026-11-02 10:00:00', NULL, '前端联调使用'
FROM pm_asset a
WHERE a.asset_no='AST-2026-0001'
  AND NOT EXISTS (SELECT 1 FROM pm_asset_record r WHERE r.asset_id=a.id AND r.remark='前端联调使用');

INSERT INTO pm_contract (contract_no, name, contract_type, party_b, amount, paid_amount, sign_date, start_date, end_date, project_id, owner_id, owner_name, status, remark, creator)
SELECT 'CT-2026-0001', '官网改版设计外包合同', 'OUTSOURCE', '杭州视界设计有限公司', 86000.00, 43000.00,
       '2026-09-05', '2026-09-10', '2026-12-20', 1, 2, '张项目经理', 'ACTIVE',
       '分三期付款，尾款验收后结清', '系统管理员'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM pm_contract WHERE contract_no='CT-2026-0001');

INSERT INTO pm_contract (contract_no, name, contract_type, party_b, amount, paid_amount, sign_date, start_date, end_date, project_id, owner_id, owner_name, status, remark, creator)
SELECT 'CT-2026-0002', '机房配电改造采购合同', 'PURCHASE', '上海正泰电气设备有限公司', 320000.00, 96000.00,
       '2026-07-08', '2026-07-15', '2026-11-30', 2, 2, '张项目经理', 'ACTIVE',
       '含 UPS 与配电柜，需现场验收', '系统管理员'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM pm_contract WHERE contract_no='CT-2026-0002');

INSERT INTO pm_contract (contract_no, name, contract_type, party_b, amount, paid_amount, sign_date, start_date, end_date, project_id, owner_id, owner_name, status, remark, creator)
SELECT 'CT-2026-0003', '年度云资源服务合同', 'SERVICE', '腾讯云计算（北京）有限责任公司', 150000.00, 150000.00,
       '2025-12-01', '2026-01-01', '2026-12-31', 0, 1, '系统管理员', 'ACTIVE',
       '按年采购，已全额付清', '系统管理员'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM pm_contract WHERE contract_no='CT-2026-0003');

-- 付款计划按「合同编号 + 流水号」去重
INSERT INTO pm_contract_pay (contract_id, seq_no, amount, plan_date, pay_date, status, method, remark, operator)
SELECT c.id, 1, 25800.00, '2026-09-15', '2026-09-15', 'PAID', '转账', '预付款 30%', '系统管理员'
FROM pm_contract c
WHERE c.contract_no='CT-2026-0001'
  AND NOT EXISTS (SELECT 1 FROM pm_contract_pay p WHERE p.contract_id=c.id AND p.seq_no=1);

INSERT INTO pm_contract_pay (contract_id, seq_no, amount, plan_date, pay_date, status, method, remark, operator)
SELECT c.id, 2, 17200.00, '2026-10-30', '2026-10-30', 'PAID', '转账', '中期款 20%', '系统管理员'
FROM pm_contract c
WHERE c.contract_no='CT-2026-0001'
  AND NOT EXISTS (SELECT 1 FROM pm_contract_pay p WHERE p.contract_id=c.id AND p.seq_no=2);

INSERT INTO pm_contract_pay (contract_id, seq_no, amount, plan_date, pay_date, status, method, remark, operator)
SELECT c.id, 3, 43000.00, '2026-12-25', NULL, 'PLAN', NULL, '尾款 50%，验收后支付', NULL
FROM pm_contract c
WHERE c.contract_no='CT-2026-0001'
  AND NOT EXISTS (SELECT 1 FROM pm_contract_pay p WHERE p.contract_id=c.id AND p.seq_no=3);

INSERT INTO pm_contract_pay (contract_id, seq_no, amount, plan_date, pay_date, status, method, remark, operator)
SELECT c.id, 1, 96000.00, '2026-07-20', '2026-07-20', 'PAID', '转账', '设备进场首付 30%', '系统管理员'
FROM pm_contract c
WHERE c.contract_no='CT-2026-0002'
  AND NOT EXISTS (SELECT 1 FROM pm_contract_pay p WHERE p.contract_id=c.id AND p.seq_no=1);

INSERT INTO pm_contract_pay (contract_id, seq_no, amount, plan_date, pay_date, status, method, remark, operator)
SELECT c.id, 2, 128000.00, '2026-11-25', NULL, 'PLAN', NULL, '到货验收后支付 40%', NULL
FROM pm_contract c
WHERE c.contract_no='CT-2026-0002'
  AND NOT EXISTS (SELECT 1 FROM pm_contract_pay p WHERE p.contract_id=c.id AND p.seq_no=2);

INSERT INTO pm_contract_pay (contract_id, seq_no, amount, plan_date, pay_date, status, method, remark, operator)
SELECT c.id, 3, 96000.00, '2027-01-15', NULL, 'PLAN', NULL, '质保金 30%', NULL
FROM pm_contract c
WHERE c.contract_no='CT-2026-0002'
  AND NOT EXISTS (SELECT 1 FROM pm_contract_pay p WHERE p.contract_id=c.id AND p.seq_no=3);

INSERT INTO pm_contract_pay (contract_id, seq_no, amount, plan_date, pay_date, status, method, remark, operator)
SELECT c.id, 1, 150000.00, '2026-01-05', '2026-01-05', 'PAID', '转账', '全年一次性支付', '系统管理员'
FROM pm_contract c
WHERE c.contract_no='CT-2026-0003'
  AND NOT EXISTS (SELECT 1 FROM pm_contract_pay p WHERE p.contract_id=c.id AND p.seq_no=1);

-- 变更记录按「合同编号 + 版本号」去重
INSERT INTO pm_contract_change (contract_id, version, old_amount, new_amount, old_end_date, new_end_date, reason, operator, create_time)
SELECT c.id, 2, 80000.00, 86000.00, '2026-12-10', '2026-12-20',
       '增加两个二级页面设计，金额与工期同步调整', '系统管理员', '2026-10-12 11:00:00'
FROM pm_contract c
WHERE c.contract_no='CT-2026-0001'
  AND NOT EXISTS (SELECT 1 FROM pm_contract_change g WHERE g.contract_id=c.id AND g.version=2);
