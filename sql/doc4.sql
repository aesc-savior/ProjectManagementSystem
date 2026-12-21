ALTER TABLE `pm_doc`
  ADD COLUMN `file_hash` varchar(64) NULL DEFAULT NULL COMMENT '文件SHA-256哈希' AFTER `path`,
  ADD COLUMN `del_time` datetime NULL DEFAULT NULL COMMENT '移入回收站时间' AFTER `del_flag`;