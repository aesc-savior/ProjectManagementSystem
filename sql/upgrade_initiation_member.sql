-- =====================================================================
-- 增量脚本：项目立项（PM-124~127） + 成员与角色（PM-232~236）
-- 可重复执行
-- 执行：mysql ... pm < sql/upgrade_initiation_member.sql
-- =====================================================================

USE pm;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS pm_initiation (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  init_no       VARCHAR(32)  NOT NULL,
  title         VARCHAR(200) NOT NULL,
  project_type  VARCHAR(16)  NOT NULL DEFAULT 'RND',
  budget        DECIMAL(12,2) NOT NULL DEFAULT 0,
  dept          VARCHAR(64)  DEFAULT NULL,
  applicant_id  BIGINT       DEFAULT NULL,
  applicant     VARCHAR(64)  DEFAULT NULL,
  reason        VARCHAR(1000) DEFAULT NULL,
  attach_name   VARCHAR(255) DEFAULT NULL,
  attach_path   VARCHAR(500) DEFAULT NULL,
  status        VARCHAR(16)  NOT NULL DEFAULT 'PENDING',
  approver_id   BIGINT       DEFAULT NULL,
  approver      VARCHAR(64)  DEFAULT NULL,
  opinion       VARCHAR(500) DEFAULT NULL,
  approve_time  DATETIME     DEFAULT NULL,
  create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  del_flag      TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_init_no (init_no),
  KEY idx_init_time (create_time),
  KEY idx_init_type (project_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='项目立项申请单';

CREATE TABLE IF NOT EXISTS pm_initiation_approval (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  initiation_id BIGINT       NOT NULL,
  action        VARCHAR(16)  NOT NULL,
  opinion       VARCHAR(500) DEFAULT NULL,
  operator_id   BIGINT       DEFAULT NULL,
  operator      VARCHAR(64)  DEFAULT NULL,
  create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_init_approval (initiation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='立项审批记录';

-- 幂等加列：成员投入比例
DROP PROCEDURE IF EXISTS pm_add_col_member;
DELIMITER $$
CREATE PROCEDURE pm_add_col_member()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'pm_project_member'
                   AND column_name = 'allocation') THEN
    ALTER TABLE pm_project_member ADD COLUMN allocation INT NOT NULL DEFAULT 100 COMMENT '投入比例(%)';
  END IF;
END$$
DELIMITER ;
CALL pm_add_col_member();
DROP PROCEDURE IF EXISTS pm_add_col_member;

-- 演示数据（表为空时才插入）
INSERT INTO pm_initiation (init_no, title, project_type, budget, dept, applicant_id, applicant, reason,
                           status, approver_id, approver, opinion, approve_time, create_time)
SELECT 'LX-2026-0001', '2026 年官网改版立项申请', 'RND', 200000, '研发部',
       (SELECT id FROM pm_user WHERE login_id='pm'), '张项目经理',
       '官网视觉与信息架构重做，含 PC 与移动端', 'APPROVED',
       (SELECT id FROM pm_user WHERE login_id='admin'), '系统管理员', '预算合理，同意立项', NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM pm_initiation);

INSERT INTO pm_initiation (init_no, title, project_type, budget, dept, applicant_id, applicant, reason,
                           status, approver_id, approver, opinion, approve_time, create_time)
SELECT 'LX-2026-0002', '数据中心机房建设立项申请', 'BUILD', 800000, '建设部',
       (SELECT id FROM pm_user WHERE login_id='pm'), '张项目经理',
       '二期机房扩容与配电改造', 'PENDING', NULL, NULL, NULL, NULL, NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM pm_initiation WHERE init_no='LX-2026-0002');

INSERT INTO pm_initiation (init_no, title, project_type, budget, dept, applicant_id, applicant, reason,
                           status, approver_id, approver, opinion, approve_time, create_time)
SELECT 'LX-2025-0001', '2025 年移动端重构立项申请', 'RND', 300000, '研发部',
       (SELECT id FROM pm_user WHERE login_id='pm'), '张项目经理',
       'App 与小程序统一技术栈', 'REJECTED',
       (SELECT id FROM pm_user WHERE login_id='admin'), '系统管理员', '预算偏高，退回重新评估', NOW(), DATE_SUB(NOW(), INTERVAL 200 DAY)
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM pm_initiation WHERE init_no='LX-2025-0001');

INSERT INTO pm_initiation_approval (initiation_id, action, opinion, operator_id, operator, create_time)
SELECT i.id, 'SUBMIT', '提交立项申请', i.applicant_id, i.applicant, i.create_time
FROM pm_initiation i
WHERE NOT EXISTS (SELECT 1 FROM pm_initiation_approval a WHERE a.initiation_id = i.id AND a.action = 'SUBMIT');

INSERT INTO pm_initiation_approval (initiation_id, action, opinion, operator_id, operator, create_time)
SELECT i.id, i.status, i.opinion, i.approver_id, i.approver, COALESCE(i.approve_time, NOW())
FROM pm_initiation i
WHERE i.status IN ('APPROVED','REJECTED')
  AND NOT EXISTS (SELECT 1 FROM pm_initiation_approval a
                  WHERE a.initiation_id = i.id AND a.action = i.status);

SELECT TABLE_NAME FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME IN ('pm_initiation', 'pm_initiation_approval');
