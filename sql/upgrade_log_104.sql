-- =====================================================================
-- PM-104 操作日志增强：增加“结果”列（SUCCESS/FAILED）
-- 适用：已有库执行一次；新建库直接执行 sql/pm_all.sql 即可（已包含）
-- 说明：历史日志默认标记为成功；登录失败由 AuthServlet 以 FAILED + LOGIN_FAIL 记录
-- =====================================================================

ALTER TABLE pm_log
    ADD COLUMN result VARCHAR(16) NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS/FAILED';
