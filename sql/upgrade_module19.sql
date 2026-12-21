-- =====================================================================
-- 项目管理系统 · 增量升级脚本：模块 19 账号与登录安全
-- 覆盖：PM-243（密码策略/账号有效期/登录白名单，可改字段白名单 + 留痕）
--       PM-244（打印账号开通回执单，含初始密码信封栏）
--       PM-245（活跃账号数、登录失败率、异地登录次数统计）
--       PM-246（登录详情：设备、IP、地点、失败原因、历史会话）
--
-- 用法：mysql -uroot -p --default-character-set=utf8mb4 < sql/upgrade_module19.sql
-- 说明：可重复执行；只加列、建表、补默认策略，不删除任何既有数据。
--       若库名不是 pm，请先修改下一行 USE。
-- =====================================================================

USE pm;
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 幂等加列（MySQL 8.0 不支持 ADD COLUMN IF NOT EXISTS）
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

-- 账号有效期（空=按全局策略默认）、最近改密时间、最近一次成功登录信息
CALL pm_add_column('pm_user', 'expire_time',
                   'DATETIME DEFAULT NULL COMMENT ''账号有效期至（空=按安全策略默认）''');
CALL pm_add_column('pm_user', 'pwd_update_time',
                   'DATETIME DEFAULT NULL COMMENT ''最近一次修改密码时间''');
CALL pm_add_column('pm_user', 'last_login_time',
                   'DATETIME DEFAULT NULL COMMENT ''最近一次成功登录时间''');
CALL pm_add_column('pm_user', 'last_login_ip',
                   'VARCHAR(64) DEFAULT NULL COMMENT ''最近一次成功登录 IP''');
CALL pm_add_column('pm_user', 'last_login_location',
                   'VARCHAR(128) DEFAULT NULL COMMENT ''最近一次成功登录地点''');
CALL pm_add_column('pm_user', 'last_login_device',
                   'VARCHAR(255) DEFAULT NULL COMMENT ''最近一次成功登录设备''');

DROP PROCEDURE IF EXISTS pm_add_column;

-- 历史账号用建号时间作为初始改密时间，避免密码有效期从“空”起算
UPDATE pm_user SET pwd_update_time = create_time WHERE pwd_update_time IS NULL;

-- ---------------------------------------------------------------------
-- 安全策略（单例，id 固定为 1）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS pm_security_policy (
    id                   TINYINT      NOT NULL,
    password_min_length  INT          NOT NULL DEFAULT 6 COMMENT '密码最小长度 6~64',
    require_upper        TINYINT      NOT NULL DEFAULT 0 COMMENT '必须含大写字母',
    require_lower        TINYINT      NOT NULL DEFAULT 0 COMMENT '必须含小写字母',
    require_digit        TINYINT      NOT NULL DEFAULT 0 COMMENT '必须含数字',
    require_special      TINYINT      NOT NULL DEFAULT 0 COMMENT '必须含特殊字符（非字母数字）',
    password_expire_days INT          NOT NULL DEFAULT 0 COMMENT '密码有效期（天），0=永不过期',
    account_valid_days   INT          NOT NULL DEFAULT 0 COMMENT '账号默认有效期（天），0=永久；仅对未单独指定到期日的账号生效',
    login_whitelist      TEXT         NULL COMMENT '登录白名单，每行一个 IP / 通配 / CIDR；空=不限制',
    update_time          DATETIME     DEFAULT NULL,
    update_by            VARCHAR(64)  DEFAULT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='账号与登录安全策略';

-- 默认策略保持与升级前兼容：最小长度 6、无复杂度要求、密码/账号均不自动过期、白名单为空
INSERT IGNORE INTO pm_security_policy
    (id, password_min_length, require_upper, require_lower, require_digit, require_special,
     password_expire_days, account_valid_days, login_whitelist, update_time, update_by)
VALUES (1, 6, 0, 0, 0, 0, 0, 0, '', NOW(), 'system');

-- ---------------------------------------------------------------------
-- 登录明细（每个登录尝试一行；成功登录同时是一条会话）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS pm_login_log (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    user_id       BIGINT       NOT NULL DEFAULT 0 COMMENT '账号ID，账号不存在时为 0',
    login_id      VARCHAR(64)  DEFAULT NULL COMMENT '尝试登录的账号',
    user_name     VARCHAR(64)  DEFAULT NULL COMMENT '姓名',
    login_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    login_ip      VARCHAR(64)  DEFAULT NULL,
    location      VARCHAR(128) DEFAULT NULL COMMENT '登录地点：本机/内网/公网（未解析）/代理透传',
    device        VARCHAR(255) DEFAULT NULL COMMENT '设备摘要：PC·Chrome·Windows',
    browser       VARCHAR(64)  DEFAULT NULL,
    os            VARCHAR(64)  DEFAULT NULL,
    user_agent    VARCHAR(512) DEFAULT NULL,
    session_id    VARCHAR(128) DEFAULT NULL,
    result        VARCHAR(16)  NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS/FAILED',
    fail_reason   VARCHAR(255) DEFAULT NULL,
    remote_login  TINYINT      NOT NULL DEFAULT 0 COMMENT '1=与上次成功登录 IP 不同',
    logout_time   DATETIME     DEFAULT NULL,
    logout_type   VARCHAR(16)  DEFAULT NULL COMMENT 'LOGOUT',
    PRIMARY KEY (id),
    KEY idx_login_user (user_id, login_time),
    KEY idx_login_time (login_time),
    KEY idx_login_result (result),
    KEY idx_login_session (session_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='登录明细与会话';

-- ---------------------------------------------------------------------
-- 安全配置变更留痕（修改前后值）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS pm_security_audit (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    operator_id   BIGINT       NOT NULL DEFAULT 0,
    operator_name VARCHAR(64)  DEFAULT NULL,
    action        VARCHAR(32)  NOT NULL COMMENT 'POLICY_UPDATE/ACCOUNT_EXPIRE/PASSWORD_CHANGE/RECEIPT_PRINT',
    target        VARCHAR(128) DEFAULT NULL,
    before_value  TEXT         NULL,
    after_value   TEXT         NULL,
    detail        VARCHAR(500) DEFAULT NULL,
    ip            VARCHAR(64)  DEFAULT NULL,
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_audit_time (create_time),
    KEY idx_audit_action (action)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='账号与登录安全变更留痕';

-- ---------------------------------------------------------------------
-- 自检
-- ---------------------------------------------------------------------
SELECT COLUMN_NAME FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pm_user'
   AND COLUMN_NAME IN ('expire_time', 'pwd_update_time', 'last_login_time',
                       'last_login_ip', 'last_login_location', 'last_login_device');

SELECT TABLE_NAME FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME IN
       ('pm_security_policy', 'pm_login_log', 'pm_security_audit');

SELECT * FROM pm_security_policy WHERE id = 1;
