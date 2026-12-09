-- =====================================================================
-- 结构同步补丁（2026-12-06 master -> 本地库，幂等可重复执行）
-- =====================================================================
-- 背景：队友 12-05/12-06 提交了新模块（任务评论、任务依赖、公告未读、讨论区），
--      这些表和列只在 sql/pm.sql 里，本地库是旧结构，导致页面 500：
--        doc?action=list         -> Unknown column 'd.description'
--        notice?action=list      -> Unknown column 'n.notice_type'
--        discussion?action=list  -> Table 'pm_discussion' doesn't exist
-- 本脚本只做「补齐」：建缺失的表、加缺失的列，不删任何东西。
--
-- 用法：mysql -uroot -p --default-character-set=utf8mb4 pm < sql/upgrade_sync_1206.sql
-- =====================================================================

USE pm;
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 一、缺失的表（6 张，IF NOT EXISTS 保证幂等）
-- ---------------------------------------------------------------------

-- pm_task_comment
CREATE TABLE IF NOT EXISTS pm_task_comment (
                                 id          BIGINT        NOT NULL AUTO_INCREMENT,
                                 task_id     BIGINT        NOT NULL,
                                 user_id     BIGINT        NOT NULL,
                                 user_name   VARCHAR(64)   DEFAULT NULL,
                                 content     VARCHAR(2000) NOT NULL,
                                 parent_id   BIGINT        NOT NULL DEFAULT 0 COMMENT '回复的评论ID，0=主楼',
                                 attach_name VARCHAR(255)  DEFAULT NULL,
                                 attach_path VARCHAR(500)  DEFAULT NULL COMMENT '相对上传目录',
                                 attach_size BIGINT        NOT NULL DEFAULT 0,
                                 create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                 del_flag    TINYINT       NOT NULL DEFAULT 0,
                                 PRIMARY KEY (id),
                                 KEY idx_tc_task (task_id, id),
                                 KEY idx_tc_parent (parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务评论';

-- pm_task_comment_mention
CREATE TABLE IF NOT EXISTS pm_task_comment_mention (
                                         id          BIGINT      NOT NULL AUTO_INCREMENT,
                                         comment_id  BIGINT      NOT NULL,
                                         user_id     BIGINT      NOT NULL,
                                         user_name   VARCHAR(64) DEFAULT NULL,
                                         create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                         PRIMARY KEY (id),
                                         UNIQUE KEY uk_tcm (comment_id, user_id),
                                         KEY idx_tcm_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务评论提及';

-- pm_task_dependency
CREATE TABLE IF NOT EXISTS pm_task_dependency (
                                    id BIGINT NOT NULL AUTO_INCREMENT,
                                    project_id BIGINT NOT NULL COMMENT '所属项目',
                                    task_id BIGINT NOT NULL COMMENT '后置任务',
                                    pre_task_id BIGINT NOT NULL COMMENT '前置任务',
                                    dep_type VARCHAR(4) NOT NULL DEFAULT 'FS' COMMENT 'FS/SS/FF/SF',
                                    lag_days INT NOT NULL DEFAULT 0 COMMENT '滞后天数',
                                    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                    creator VARCHAR(64) DEFAULT NULL,
                                    PRIMARY KEY (id),
                                    UNIQUE KEY uk_task_pre (task_id, pre_task_id),
                                    KEY idx_dep_project (project_id),
                                    KEY idx_dep_pre (pre_task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务依赖关系';

-- pm_notice_user
CREATE TABLE IF NOT EXISTS pm_notice_user (
                                id          BIGINT      NOT NULL AUTO_INCREMENT,
                                notice_id   BIGINT      NOT NULL,
                                user_id     BIGINT      NOT NULL,
                                user_name   VARCHAR(64) DEFAULT NULL,
                                create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                PRIMARY KEY (id),
                                UNIQUE KEY uk_notice_user (notice_id, user_id),
                                KEY idx_notice_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公告指定接收人';

-- pm_discussion
CREATE TABLE IF NOT EXISTS pm_discussion (
                               id          BIGINT       NOT NULL AUTO_INCREMENT,
                               project_id  BIGINT       NOT NULL,
                               task_id     BIGINT       NOT NULL DEFAULT 0 COMMENT '0=项目板块，>0=任务板块',
                               title       VARCHAR(255) NOT NULL,
                               content     MEDIUMTEXT,
                               attach_name VARCHAR(255) DEFAULT NULL,
                               attach_path VARCHAR(500) DEFAULT NULL,
                               attach_size BIGINT       NOT NULL DEFAULT 0,
                               creator_id  BIGINT       DEFAULT NULL,
                               creator     VARCHAR(64)  DEFAULT NULL,
                               status      VARCHAR(16)  NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/CLOSED',
                               create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                               update_time DATETIME     DEFAULT NULL,
                               del_flag    TINYINT      NOT NULL DEFAULT 0,
                               PRIMARY KEY (id),
                               KEY idx_disc_project (project_id, id),
                               KEY idx_disc_task (task_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='讨论区主题';

-- pm_discussion_reply
CREATE TABLE IF NOT EXISTS pm_discussion_reply (
                                     id            BIGINT        NOT NULL AUTO_INCREMENT,
                                     discussion_id BIGINT        NOT NULL,
                                     user_id       BIGINT        NOT NULL,
                                     user_name     VARCHAR(64)   DEFAULT NULL,
                                     content       VARCHAR(2000) NOT NULL,
                                     parent_id     BIGINT        NOT NULL DEFAULT 0,
                                     attach_name   VARCHAR(255)  DEFAULT NULL,
                                     attach_path   VARCHAR(500)  DEFAULT NULL,
                                     attach_size   BIGINT        NOT NULL DEFAULT 0,
                                     create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                     del_flag      TINYINT       NOT NULL DEFAULT 0,
                                     PRIMARY KEY (id),
                                     KEY idx_dr_disc (discussion_id, id),
                                     KEY idx_dr_parent (parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='讨论区回复';

-- ---------------------------------------------------------------------
-- 二、缺失的列
-- ---------------------------------------------------------------------

-- pm_doc.description / tags / category（文档模块 12-05 新增）
SET @has:= (SELECT COUNT(*) FROM information_schema.columns
            WHERE table_schema=DATABASE() AND table_name='pm_doc' AND column_name='description');
SET @s:= IF(@has=0,'ALTER TABLE pm_doc ADD COLUMN description VARCHAR(500) DEFAULT NULL COMMENT ''文档说明'' AFTER name','SELECT ''pm_doc.description 已存在'' AS msg');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @has:= (SELECT COUNT(*) FROM information_schema.columns
            WHERE table_schema=DATABASE() AND table_name='pm_doc' AND column_name='tags');
SET @s:= IF(@has=0,'ALTER TABLE pm_doc ADD COLUMN tags VARCHAR(200) DEFAULT NULL COMMENT ''标签，逗号分隔'' AFTER description','SELECT ''pm_doc.tags 已存在'' AS msg');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @has:= (SELECT COUNT(*) FROM information_schema.columns
            WHERE table_schema=DATABASE() AND table_name='pm_doc' AND column_name='category');
SET @s:= IF(@has=0,'ALTER TABLE pm_doc ADD COLUMN category VARCHAR(32) DEFAULT NULL COMMENT ''分类'' AFTER tags','SELECT ''pm_doc.category 已存在'' AS msg');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- pm_notice.notice_type / meeting_id（公告模块 12-05 新增）
SET @has:= (SELECT COUNT(*) FROM information_schema.columns
            WHERE table_schema=DATABASE() AND table_name='pm_notice' AND column_name='notice_type');
SET @s:= IF(@has=0,'ALTER TABLE pm_notice ADD COLUMN notice_type VARCHAR(16) NOT NULL DEFAULT ''NORMAL'' COMMENT ''NORMAL/MEETING'' AFTER title','SELECT ''pm_notice.notice_type 已存在'' AS msg');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @has:= (SELECT COUNT(*) FROM information_schema.columns
            WHERE table_schema=DATABASE() AND table_name='pm_notice' AND column_name='meeting_id');
SET @s:= IF(@has=0,'ALTER TABLE pm_notice ADD COLUMN meeting_id BIGINT DEFAULT NULL COMMENT ''关联会议'' AFTER notice_type','SELECT ''pm_notice.meeting_id 已存在'' AS msg');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------
-- 三、自检
-- ---------------------------------------------------------------------
SELECT '表' AS 类型, COUNT(*) AS 已就绪 FROM information_schema.tables
 WHERE table_schema=DATABASE() AND table_name IN
   ('pm_task_comment','pm_task_comment_mention','pm_task_dependency','pm_notice_user','pm_discussion','pm_discussion_reply')
UNION ALL
SELECT 'pm_doc 列', COUNT(*) FROM information_schema.columns
 WHERE table_schema=DATABASE() AND table_name='pm_doc' AND column_name IN ('description','tags','category')
UNION ALL
SELECT 'pm_notice 列', COUNT(*) FROM information_schema.columns
 WHERE table_schema=DATABASE() AND table_name='pm_notice' AND column_name IN ('notice_type','meeting_id');
