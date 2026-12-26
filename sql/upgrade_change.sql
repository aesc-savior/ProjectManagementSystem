-- =====================================================================
-- 变更管理（FR-12 / PM-198 ~ PM-206）
-- 用途：变更申请主表、审批链子表（导入/导出/打印/统计/详情共用）
-- 用法：mysql -uroot -p --default-character-set=utf8mb4 pm_gh < sql/upgrade_change.sql
--       （如目标库名不是 pm_gh，请修改下面的 USE 语句）
-- 特性：可重复执行；只新增表，不影响已有业务表
-- =====================================================================

USE pm_gh;

CREATE TABLE IF NOT EXISTS pm_change_request (
  id             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  change_no      VARCHAR(32)   NULL DEFAULT NULL COMMENT '变更编号 BG-YYYY-0001，插入后回填',
  project_id     BIGINT        NOT NULL COMMENT '所属项目',
  title          VARCHAR(200)  NOT NULL COMMENT '变更标题',
  change_type    VARCHAR(20)   NOT NULL COMMENT '类型：SCOPE/SCHEDULE/REQUIREMENT/COST/OTHER',
  reason         VARCHAR(500)  NOT NULL COMMENT '申请原因',
  scope_desc     VARCHAR(1000) NOT NULL DEFAULT '' COMMENT '变更范围说明（可改白名单字段）',
  impact         VARCHAR(1000) NOT NULL DEFAULT '' COMMENT '影响评估（可改白名单字段）',
  status         VARCHAR(20)   NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT/SUBMITTED/APPROVED/REJECTED',
  ref_count      INT           NOT NULL DEFAULT 0 COMMENT '被引用次数，大于 0 时草稿不可删除',
  applicant_id   BIGINT        NOT NULL COMMENT '申请人用户ID',
  applicant_name VARCHAR(64)   NOT NULL DEFAULT '' COMMENT '申请人姓名',
  submit_time    DATETIME      NULL DEFAULT NULL COMMENT '提交时间',
  create_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最后修改时间',
  del_flag       TINYINT       NOT NULL DEFAULT 0 COMMENT '0 正常，1 已删除',
  del_time       DATETIME      NULL DEFAULT NULL COMMENT '删除时间',
  del_by         VARCHAR(64)   NULL DEFAULT NULL COMMENT '删除人',
  PRIMARY KEY (id),
  UNIQUE KEY uk_change_no (change_no),
  KEY idx_change_project (project_id),
  KEY idx_change_status (status),
  KEY idx_change_applicant (applicant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='变更申请';

-- ---------------------------------------------------------------------
-- 审批链子表（PM-206 详情含审批链；主表 pm_change_request 1 : N 审批节点）
-- 状态：DONE 已完成 / CURRENT 当前待审批 / WAITING 未开始 / REJECTED 已驳回
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS pm_change_approval (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  change_id     BIGINT       NOT NULL COMMENT '变更申请ID（pm_change_request.id）',
  step_no       INT          NOT NULL COMMENT '环节序号 1..N',
  node_name     VARCHAR(64)  NOT NULL COMMENT '节点名称',
  approver_name VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '审批人姓名',
  status        VARCHAR(16)  NOT NULL DEFAULT 'WAITING' COMMENT 'DONE/CURRENT/WAITING/REJECTED',
  opinion       VARCHAR(500) NOT NULL DEFAULT '' COMMENT '审批意见/处理说明',
  handle_time   DATETIME     NULL DEFAULT NULL COMMENT '处理时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_change_step (change_id, step_no),
  KEY idx_ca_change (change_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='变更申请审批链';

-- 回填历史变更申请的审批链（INSERT IGNORE 幂等，可重复执行）
INSERT IGNORE INTO pm_change_approval(change_id, step_no, node_name, approver_name, status, opinion, handle_time)
SELECT c.id, 1, '提交申请', c.applicant_name, 'DONE', '发起变更申请', COALESCE(c.submit_time, c.create_time)
FROM pm_change_request c WHERE c.del_flag=0;

INSERT IGNORE INTO pm_change_approval(change_id, step_no, node_name, approver_name, status, opinion, handle_time)
SELECT c.id, 2, '项目经理审核', IFNULL(u.user_name, ''),
       CASE c.status WHEN 'DRAFT' THEN 'WAITING' WHEN 'SUBMITTED' THEN 'CURRENT'
                     WHEN 'APPROVED' THEN 'DONE' ELSE 'REJECTED' END,
       CASE c.status WHEN 'SUBMITTED' THEN '待项目经理审核' WHEN 'APPROVED' THEN '审核通过'
                     WHEN 'REJECTED' THEN '审核驳回' ELSE '' END,
       CASE WHEN c.status IN ('APPROVED','REJECTED') THEN c.update_time ELSE NULL END
FROM pm_change_request c
LEFT JOIN pm_project p ON p.id=c.project_id
LEFT JOIN pm_user u ON u.id=p.owner_id
WHERE c.del_flag=0;

INSERT IGNORE INTO pm_change_approval(change_id, step_no, node_name, approver_name, status, opinion, handle_time)
SELECT c.id, 3, '归档生效', '系统管理员',
       CASE c.status WHEN 'APPROVED' THEN 'DONE' ELSE 'WAITING' END,
       CASE c.status WHEN 'APPROVED' THEN '归档并纳入变更台账' ELSE '' END,
       CASE WHEN c.status='APPROVED' THEN c.update_time ELSE NULL END
FROM pm_change_request c WHERE c.del_flag=0;
