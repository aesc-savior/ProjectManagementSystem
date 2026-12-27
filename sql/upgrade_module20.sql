-- =====================================================================
-- 项目管理系统 · 增量升级脚本：模块 20 数据权限与行级过滤
-- 覆盖：PM-247 新增规则、PM-248 修改规则、PM-249 导入授权矩阵、
--       PM-250 导出权限清单、PM-251 打印权限授予通知书、
--       PM-252 角色可见项目/越权拦截统计、PM-253 用户可见数据试算
--
-- 用法：mysql -uroot -p --default-character-set=utf8mb4 < sql/upgrade_module20.sql
-- 说明：可重复执行；只加列、建表和索引，不删除既有业务数据。
--       默认不写入任何授权规则，未配置规则的角色继续沿用原有
--       “管理员看全部、其他角色看本人负责/参与项目”的口径。
--       若库名不是 pm，请先修改下一行 USE。
-- =====================================================================

USE pm;
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 幂等加列 / 加索引（MySQL 8.0 不支持 ADD COLUMN/INDEX IF NOT EXISTS）
-- ---------------------------------------------------------------------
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

-- “区域”维度的数据来源：项目所属区域；由模块 20 的“项目区域”页维护
CALL pm_add_column('pm_project', 'region_name',
                   'VARCHAR(64) DEFAULT NULL COMMENT ''项目所属区域（区域维度数据权限使用）''');
CALL pm_add_index('pm_project', 'idx_project_region', '`region_name`');

DROP PROCEDURE IF EXISTS pm_add_column;
DROP PROCEDURE IF EXISTS pm_add_index;

-- 演示项目补区域；只按项目编号补齐空值，不影响其他项目
UPDATE pm_project SET region_name = '华东'
 WHERE region_name IS NULL AND project_no IN ('PM-2026-0001', 'PM-2026-0004', 'PM-2026-0005');
UPDATE pm_project SET region_name = '华北'
 WHERE region_name IS NULL AND project_no = 'PM-2026-0002';
UPDATE pm_project SET region_name = '华南'
 WHERE region_name IS NULL AND project_no = 'PM-2026-0003';

-- ---------------------------------------------------------------------
-- 数据权限规则（角色 × 维度；同一角色同一维度唯一）
-- dim_type: DEPT 部门 / REGION 区域 / SELF 本人 / CUSTOM 自定义项目
-- dim_value: DEPT/REGION 为逗号分隔的部门/区域值；SELF 为空；
--            CUSTOM 为逗号分隔的项目 id（页面保存时会把项目编号解析成 id）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS pm_data_scope (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    role_code     VARCHAR(16)   NOT NULL COMMENT 'ADMIN/PM/MEMBER/VIEWER',
    dim_type      VARCHAR(16)   NOT NULL COMMENT 'DEPT/REGION/SELF/CUSTOM',
    dim_value     VARCHAR(1000) NOT NULL DEFAULT '' COMMENT '授权范围值',
    effect_start  DATETIME      DEFAULT NULL COMMENT '生效开始',
    effect_end    DATETIME      DEFAULT NULL COMMENT '生效结束',
    remark        VARCHAR(500)  DEFAULT NULL,
    creator       VARCHAR(64)   DEFAULT NULL,
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updater       VARCHAR(64)   DEFAULT NULL,
    update_time   DATETIME      DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_dim (role_code, dim_type),
    KEY idx_scope_effect (effect_start, effect_end)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据权限行级规则';

-- ---------------------------------------------------------------------
-- 规则可见字段/脱敏字段；没有记录表示全部字段可见
-- mask_type: NONE 正常显示 / MASK 脱敏
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS pm_data_scope_field (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    scope_id    BIGINT       NOT NULL,
    field_name  VARCHAR(64)  NOT NULL COMMENT '项目字段名',
    mask_type   VARCHAR(16)  NOT NULL DEFAULT 'NONE' COMMENT 'NONE/MASK',
    PRIMARY KEY (id),
    UNIQUE KEY uk_scope_field (scope_id, field_name),
    KEY idx_field_scope (scope_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据权限可见字段';

-- ---------------------------------------------------------------------
-- 规则变更留痕
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS pm_data_scope_log (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    scope_id      BIGINT       NOT NULL DEFAULT 0,
    action        VARCHAR(32)  NOT NULL COMMENT 'ADD/UPDATE/DELETE/PRINT',
    target        VARCHAR(128) DEFAULT NULL,
    before_value  TEXT         NULL,
    after_value   TEXT         NULL,
    operator_id   BIGINT       NOT NULL DEFAULT 0,
    operator_name VARCHAR(64)  DEFAULT NULL,
    ip            VARCHAR(64)  DEFAULT NULL,
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_dslog_scope (scope_id),
    KEY idx_dslog_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据权限变更留痕';

-- ---------------------------------------------------------------------
-- 越权拦截记录（ProjectDao.canView / canManage 因行级规则拒绝时写入）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS pm_data_scope_intercept (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT       NOT NULL DEFAULT 0,
    user_name   VARCHAR(64)  DEFAULT NULL,
    role_code   VARCHAR(16)  DEFAULT NULL,
    project_id  BIGINT       NOT NULL DEFAULT 0,
    action      VARCHAR(16)  NOT NULL DEFAULT 'VIEW' COMMENT 'VIEW/MANAGE',
    detail      VARCHAR(255) DEFAULT NULL,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_intercept_role (role_code, create_time),
    KEY idx_intercept_user (user_id, create_time),
    KEY idx_intercept_project (project_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据权限越权拦截记录';

-- ---------------------------------------------------------------------
-- 自检
-- ---------------------------------------------------------------------
SELECT COLUMN_NAME FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pm_project'
   AND COLUMN_NAME = 'region_name';

SELECT TABLE_NAME FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME IN
       ('pm_data_scope', 'pm_data_scope_field', 'pm_data_scope_log', 'pm_data_scope_intercept');

SELECT COUNT(*) AS default_rule_count FROM pm_data_scope;
