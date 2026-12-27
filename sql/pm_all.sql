-- =====================================================================
-- 说明：
--   1) 脚本开头会先 DROP DATABASE pm 再整体重建，原有数据会被清空，执行前请备份；
--   2) 包含全部表结构、索引和演示数据（4 个演示账号，密码均为 123456）；
--   3) 覆盖：项目、任务与依赖、周报、文档、公告（含附件/签收/阅读/推送）、会议与纪要、
--      资产与合同、讨论区、审批、罚款、统计、用户与权限、日志、站内提醒、待办、
--      小程序（openid 绑定与 token）；
-- =====================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP DATABASE IF EXISTS `pm`;

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `pm` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `pm`;
DROP TABLE IF EXISTS `pm_approval`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_approval` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `biz_type` varchar(32) NOT NULL COMMENT 'TASK_DELAY/PROJECT_DELAY/EXPENSE',
  `biz_id` bigint NOT NULL,
  `title` varchar(255) NOT NULL,
  `applicant_id` bigint NOT NULL,
  `applicant` varchar(64) DEFAULT NULL,
  `approver_id` bigint DEFAULT NULL,
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
  `detail` varchar(1000) DEFAULT NULL COMMENT '延期原因/新日期等',
  `old_date` date DEFAULT NULL COMMENT '延期前原截止日',
  `new_date` date DEFAULT NULL COMMENT '延期后新截止日',
  `opinion` varchar(500) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `approve_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_status` (`status`),
  KEY `idx_approver` (`approver_id`),
  KEY `idx_biz` (`biz_type`,`biz_id`,`status`),
  KEY `idx_applicant` (`applicant_id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='审批';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_approval` WRITE;
/*!40000 ALTER TABLE `pm_approval` DISABLE KEYS */;
INSERT INTO `pm_approval` VALUES (1,'TASK_DELAY',3,'任务延期申请：前端开发',3,'李四',2,'PENDING','设计稿两次变更，需重做案例页。',NULL,'2026-12-10',NULL,'2026-11-13 10:20:00',NULL),(2,'TASK_DELAY',7,'任务延期申请：联调测试',2,'张项目经理',2,'APPROVED','后端接口延期。',NULL,'2026-12-24',NULL,'2026-11-05 09:00:00',NULL);
/*!40000 ALTER TABLE `pm_approval` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_asset`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_asset` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `asset_no` varchar(32) NOT NULL COMMENT '资产编号，全局唯一',
  `name` varchar(128) NOT NULL COMMENT '资产名称',
  `category` varchar(16) NOT NULL DEFAULT 'DEVICE' COMMENT 'DEVICE设备/MATERIAL材料/TOOL工具',
  `spec` varchar(128) DEFAULT NULL COMMENT '规格型号',
  `unit` varchar(16) NOT NULL DEFAULT '台',
  `quantity` int NOT NULL DEFAULT '0' COMMENT '入库总量',
  `available_qty` int NOT NULL DEFAULT '0' COMMENT '在库数量',
  `lent_qty` int NOT NULL DEFAULT '0' COMMENT '借出数量',
  `status` varchar(16) NOT NULL DEFAULT 'IDLE' COMMENT 'IDLE闲置/IN_USE在用/REPAIR维修/SCRAP报废',
  `threshold` int NOT NULL DEFAULT '0' COMMENT '库存预警阈值',
  `location` varchar(128) DEFAULT NULL,
  `keeper` varchar(64) DEFAULT NULL,
  `project_id` bigint NOT NULL DEFAULT '0',
  `price` decimal(12,2) NOT NULL DEFAULT '0.00',
  `purchase_date` date DEFAULT NULL,
  `remark` varchar(500) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `creator` varchar(64) DEFAULT NULL,
  `del_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_asset_no` (`asset_no`),
  KEY `idx_asset_status` (`status`),
  KEY `idx_asset_project` (`project_id`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='资产台账';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_asset` WRITE;
/*!40000 ALTER TABLE `pm_asset` DISABLE KEYS */;
INSERT INTO `pm_asset` VALUES (1,'AST-2026-0001','开发用笔记本','DEVICE','ThinkPad T14 / i7 / 32G','台',12,3,9,'IN_USE',2,'A 座 3 层器材室','张项目经理',1,9800.00,'2026-03-12','研发同事长期借用','2026-12-13 14:22:44','系统管理员',0),(2,'AST-2026-0002','投影仪','DEVICE','爱普生 CB-X06','台',4,1,2,'IN_USE',1,'A 座 2 层会议区','系统管理员',0,3200.00,'2026-01-20','会议与培训共用，1 台维修中','2026-12-13 14:22:44','系统管理员',0),(3,'AST-2026-0003','A4 打印纸','MATERIAL','70g / 500 张每包','包',60,8,0,'IDLE',10,'B 座 1 层仓库','王五',0,22.00,'2026-10-08','在库低于阈值需补货','2026-12-13 14:22:44','系统管理员',0),(4,'AST-2026-0004','网线测试仪','TOOL','FLUKE MS2-100','台',2,2,0,'IDLE',1,'A 座 3 层工具柜','李四',2,2600.00,'2026-05-15','机房验收专用','2026-12-13 14:22:44','系统管理员',0),(5,'AST-2026-0005','旧显示器','DEVICE','Dell U2412M / 24 寸','台',6,0,0,'SCRAP',0,'B 座 1 层待处置区','系统管理员',0,0.00,'2018-06-01','屏幕老化，待报废处置','2026-12-13 14:22:44','系统管理员',0);
/*!40000 ALTER TABLE `pm_asset` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_asset_record`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_asset_record` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `asset_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `user_name` varchar(64) DEFAULT NULL,
  `project_id` bigint NOT NULL DEFAULT '0',
  `qty` int NOT NULL DEFAULT '1',
  `action` varchar(16) NOT NULL DEFAULT 'BORROW' COMMENT 'BORROW/RETURN/STATUS',
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/IN_USE/REJECTED/RETURNED/DONE',
  `from_status` varchar(16) DEFAULT NULL,
  `to_status` varchar(16) DEFAULT NULL,
  `apply_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `approver` varchar(64) DEFAULT NULL,
  `approve_time` datetime DEFAULT NULL,
  `return_time` datetime DEFAULT NULL,
  `remark` varchar(300) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_rec_asset` (`asset_id`),
  KEY `idx_rec_user` (`user_id`),
  KEY `idx_rec_status` (`status`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='资产领用归还流水';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_asset_record` WRITE;
/*!40000 ALTER TABLE `pm_asset_record` DISABLE KEYS */;
INSERT INTO `pm_asset_record` VALUES (1,1,3,'李四',1,1,'BORROW','IN_USE',NULL,NULL,'2026-11-02 09:10:00','系统管理员','2026-11-02 10:00:00',NULL,'前端联调使用');
/*!40000 ALTER TABLE `pm_asset_record` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_contract`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_contract` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `contract_no` varchar(32) NOT NULL COMMENT '合同编号，全局唯一',
  `name` varchar(128) NOT NULL,
  `contract_type` varchar(16) NOT NULL DEFAULT 'PURCHASE' COMMENT 'PURCHASE/SERVICE/OUTSOURCE/OTHER',
  `party_b` varchar(128) NOT NULL COMMENT '对方单位',
  `amount` decimal(12,2) NOT NULL DEFAULT '0.00',
  `paid_amount` decimal(12,2) NOT NULL DEFAULT '0.00',
  `sign_date` date DEFAULT NULL,
  `start_date` date DEFAULT NULL,
  `end_date` date DEFAULT NULL,
  `project_id` bigint NOT NULL DEFAULT '0',
  `owner_id` bigint NOT NULL DEFAULT '0',
  `owner_name` varchar(64) DEFAULT NULL,
  `status` varchar(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/ACTIVE/CHANGED/ARCHIVED/VOID',
  `version` int NOT NULL DEFAULT '1',
  `file_name` varchar(255) DEFAULT NULL,
  `remark` varchar(500) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `creator` varchar(64) DEFAULT NULL,
  `del_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_contract_no` (`contract_no`),
  KEY `idx_ct_status` (`status`),
  KEY `idx_ct_end` (`end_date`),
  KEY `idx_ct_project` (`project_id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='合同台账';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_contract` WRITE;
/*!40000 ALTER TABLE `pm_contract` DISABLE KEYS */;
INSERT INTO `pm_contract` VALUES (1,'CT-2026-0001','官网改版设计外包合同','OUTSOURCE','杭州视界设计有限公司',86000.00,43000.00,'2026-09-05','2026-09-10','2026-12-20',1,2,'张项目经理','ACTIVE',1,NULL,'分三期付款，尾款验收后结清','2026-12-13 14:22:44','系统管理员',0),(2,'CT-2026-0002','机房配电改造采购合同','PURCHASE','上海正泰电气设备有限公司',320000.00,96000.00,'2026-07-08','2026-07-15','2026-11-30',2,2,'张项目经理','ACTIVE',1,NULL,'含 UPS 与配电柜，需现场验收','2026-12-13 14:22:44','系统管理员',0),(3,'CT-2026-0003','年度云资源服务合同','SERVICE','腾讯云计算（北京）有限责任公司',150000.00,150000.00,'2025-12-01','2026-01-01','2026-12-31',0,1,'系统管理员','ACTIVE',1,NULL,'按年采购，已全额付清','2026-12-13 14:22:44','系统管理员',0);
/*!40000 ALTER TABLE `pm_contract` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_contract_change`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_contract_change` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `contract_id` bigint NOT NULL,
  `version` int NOT NULL DEFAULT '1',
  `old_amount` decimal(12,2) NOT NULL DEFAULT '0.00',
  `new_amount` decimal(12,2) NOT NULL DEFAULT '0.00',
  `old_end_date` date DEFAULT NULL,
  `new_end_date` date DEFAULT NULL,
  `reason` varchar(500) DEFAULT NULL,
  `operator` varchar(64) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_chg_contract` (`contract_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='合同变更记录';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_contract_change` WRITE;
/*!40000 ALTER TABLE `pm_contract_change` DISABLE KEYS */;
INSERT INTO `pm_contract_change` VALUES (1,1,2,80000.00,86000.00,'2026-12-10','2026-12-20','增加两个二级页面设计，金额与工期同步调整','系统管理员','2026-10-12 11:00:00');
/*!40000 ALTER TABLE `pm_contract_change` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_contract_pay`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_contract_pay` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `contract_id` bigint NOT NULL,
  `seq_no` int NOT NULL DEFAULT '1',
  `amount` decimal(12,2) NOT NULL DEFAULT '0.00',
  `plan_date` date DEFAULT NULL,
  `pay_date` date DEFAULT NULL,
  `status` varchar(16) NOT NULL DEFAULT 'PLAN' COMMENT 'PLAN/PAID',
  `method` varchar(32) DEFAULT NULL,
  `remark` varchar(300) DEFAULT NULL,
  `operator` varchar(64) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_pay_contract` (`contract_id`)
) ENGINE=InnoDB AUTO_INCREMENT=8 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='合同付款计划与记录';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_contract_pay` WRITE;
/*!40000 ALTER TABLE `pm_contract_pay` DISABLE KEYS */;
INSERT INTO `pm_contract_pay` VALUES (1,1,1,25800.00,'2026-09-15','2026-09-15','PAID','转账','预付款 30%','系统管理员','2026-12-13 14:22:44'),(2,1,2,17200.00,'2026-10-30','2026-10-30','PAID','转账','中期款 20%','系统管理员','2026-12-13 14:22:44'),(3,1,3,43000.00,'2026-12-25',NULL,'PLAN',NULL,'尾款 50%，验收后支付',NULL,'2026-12-13 14:22:44'),(4,2,1,96000.00,'2026-07-20','2026-07-20','PAID','转账','设备进场首付 30%','系统管理员','2026-12-13 14:22:44'),(5,2,2,128000.00,'2026-11-25',NULL,'PLAN',NULL,'到货验收后支付 40%',NULL,'2026-12-13 14:22:44'),(6,2,3,96000.00,'2027-01-15',NULL,'PLAN',NULL,'质保金 30%',NULL,'2026-12-13 14:22:44'),(7,3,1,150000.00,'2026-01-05','2026-01-05','PAID','转账','全年一次性支付','系统管理员','2026-12-13 14:22:44');
/*!40000 ALTER TABLE `pm_contract_pay` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_discussion`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_discussion` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `project_id` bigint NOT NULL,
  `task_id` bigint NOT NULL DEFAULT '0' COMMENT '0=项目板块，>0=任务板块',
  `title` varchar(255) NOT NULL,
  `content` mediumtext,
  `attach_name` varchar(255) DEFAULT NULL,
  `attach_path` varchar(500) DEFAULT NULL,
  `attach_size` bigint NOT NULL DEFAULT '0',
  `creator_id` bigint DEFAULT NULL,
  `creator` varchar(64) DEFAULT NULL,
  `status` varchar(16) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/CLOSED',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT NULL,
  `del_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_disc_project` (`project_id`,`id`),
  KEY `idx_disc_task` (`task_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='讨论区主题';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_discussion` WRITE;
/*!40000 ALTER TABLE `pm_discussion` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_discussion` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_discussion_reply`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_discussion_reply` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `discussion_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `user_name` varchar(64) DEFAULT NULL,
  `content` varchar(2000) NOT NULL,
  `parent_id` bigint NOT NULL DEFAULT '0',
  `attach_name` varchar(255) DEFAULT NULL,
  `attach_path` varchar(500) DEFAULT NULL,
  `attach_size` bigint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `del_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_dr_disc` (`discussion_id`,`id`),
  KEY `idx_dr_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='讨论区回复';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_discussion_reply` WRITE;
/*!40000 ALTER TABLE `pm_discussion_reply` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_discussion_reply` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_doc`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_doc` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `project_id` bigint NOT NULL,
  `task_id` bigint NOT NULL DEFAULT '0',
  `name` varchar(255) NOT NULL,
  `description` varchar(500) DEFAULT NULL COMMENT '文档说明',
  `tags` varchar(255) DEFAULT NULL COMMENT '标签，逗号分隔',
  `category` varchar(64) DEFAULT NULL COMMENT '分类/文件夹',
  `ext` varchar(16) DEFAULT NULL,
  `size` bigint NOT NULL DEFAULT '0',
  `path` varchar(500) NOT NULL,
  `version` int NOT NULL DEFAULT '1',
  `visibility` varchar(16) NOT NULL DEFAULT 'PROJECT' COMMENT 'PUBLIC/PROJECT/PRIVATE',
  `uploader_id` bigint DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `del_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_project` (`project_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目文档';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_doc` WRITE;
/*!40000 ALTER TABLE `pm_doc` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_doc` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_doc_permission`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_doc_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `doc_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_doc_user` (`doc_id`,`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='文档指定人员权限';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_doc_permission` WRITE;
/*!40000 ALTER TABLE `pm_doc_permission` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_doc_permission` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_fine`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_fine` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `project_id` bigint NOT NULL,
  `user_id` bigint NOT NULL COMMENT '被罚人（项目经理）',
  `user_name` varchar(64) DEFAULT NULL,
  `amount` decimal(10,2) NOT NULL DEFAULT '0.00',
  `reason` varchar(500) DEFAULT NULL,
  `status` varchar(16) NOT NULL DEFAULT 'UNPAID' COMMENT 'UNPAID/PAID',
  `due_date` date DEFAULT NULL COMMENT '超期截止日',
  `reduce_amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '已减免金额',
  `reduce_apply` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '申请中的减免金额',
  `reduce_time` datetime DEFAULT NULL COMMENT '减免生效时间',
  `trade_no` varchar(64) DEFAULT NULL,
  `pay_time` datetime DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_project_term` (`project_id`,`due_date`),
  KEY `idx_project` (`project_id`),
  KEY `idx_user_status` (`user_id`,`status`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='罚款单';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_fine` WRITE;
/*!40000 ALTER TABLE `pm_fine` DISABLE KEYS */;
INSERT INTO `pm_fine` VALUES (1,5,1,'系统管理员',13800.00,'项目「年度审计支持」超期 138 天，按 100 元/天计。','UNPAID','2026-06-30',0.00,0.00,NULL,NULL,NULL,'2026-12-13 14:22:41');
/*!40000 ALTER TABLE `pm_fine` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_fine_rule`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_fine_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键，固定用 1',
  `per_day` int NOT NULL DEFAULT '100' COMMENT '超期每天罚款金额（元）',
  `remark` varchar(255) DEFAULT NULL COMMENT '改价说明',
  `update_by` varchar(64) DEFAULT NULL COMMENT '最后修改人',
  `update_time` datetime DEFAULT NULL COMMENT '最后修改时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='罚款规则（单行配置）';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_fine_rule` WRITE;
/*!40000 ALTER TABLE `pm_fine_rule` DISABLE KEYS */;
INSERT INTO `pm_fine_rule` VALUES (1,100,'系统默认单价','system','2026-12-13 14:22:44');
/*!40000 ALTER TABLE `pm_fine_rule` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` varchar(64) DEFAULT NULL,
  `user_name` varchar(64) DEFAULT NULL,
  `action` varchar(16) NOT NULL COMMENT 'LOGIN/ADD/UPDATE/DELETE/ARCHIVE/SUBMIT/APPROVE/UPLOAD/DOWNLOAD/PAY',
  `target` varchar(128) DEFAULT NULL,
  `detail` varchar(500) DEFAULT NULL,
  `ip` varchar(64) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_time` (`create_time`),
  KEY `idx_action` (`action`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_log` WRITE;
/*!40000 ALTER TABLE `pm_log` DISABLE KEYS */;
INSERT INTO `pm_log` VALUES (1,'1','系统管理员','LOGIN','user:1','演示数据初始化','127.0.0.1','2026-12-13 14:22:41'),(2,'2','张项目经理','ADD','project:1','创建项目：官网改版项目','127.0.0.1','2026-12-13 14:22:41'),(3,'3','李四','SUBMIT','weekly:1','提交 2026-W45 周报','127.0.0.1','2026-12-13 14:22:41');
/*!40000 ALTER TABLE `pm_log` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_meeting`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_meeting` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `topic` varchar(255) NOT NULL COMMENT '会议主题',
  `project_id` bigint NOT NULL DEFAULT '0' COMMENT '关联项目，0=不关联',
  `start_time` datetime NOT NULL COMMENT '开始时间',
  `end_time` datetime NOT NULL COMMENT '结束时间',
  `location` varchar(255) DEFAULT NULL COMMENT '地点',
  `agenda` text COMMENT '议程',
  `organizer_id` bigint DEFAULT NULL COMMENT '组织人ID',
  `organizer` varchar(64) DEFAULT NULL COMMENT '组织人姓名快照',
  `status` varchar(16) NOT NULL DEFAULT 'PUBLISHED' COMMENT 'PUBLISHED/CANCELED',
  `cancel_reason` varchar(500) DEFAULT NULL COMMENT '取消理由',
  `cancel_time` datetime DEFAULT NULL COMMENT '取消时间',
  `attach_name` varchar(255) DEFAULT NULL COMMENT '附件原名',
  `attach_path` varchar(500) DEFAULT NULL COMMENT '相对上传目录的路径',
  `attach_size` bigint NOT NULL DEFAULT '0' COMMENT '附件字节数',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '最后修改时间',
  `creator` varchar(64) DEFAULT NULL COMMENT '创建人姓名快照',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '0正常/1删除',
  PRIMARY KEY (`id`),
  KEY `idx_meeting_time` (`start_time`),
  KEY `idx_meeting_project` (`project_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='会议';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_meeting` WRITE;
/*!40000 ALTER TABLE `pm_meeting` DISABLE KEYS */;
INSERT INTO `pm_meeting` VALUES (1,'官网改版周例会',1,'2026-11-27 14:00:00','2026-11-27 15:00:00','三楼会议室','1. 本周进度\n2. 联调风险',2,'张项目经理','PUBLISHED',NULL,NULL,NULL,NULL,0,'2026-11-20 10:00:00',NULL,NULL,0);
/*!40000 ALTER TABLE `pm_meeting` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_meeting_attendee`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_meeting_attendee` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `meeting_id` bigint NOT NULL COMMENT '会议ID',
  `user_id` bigint NOT NULL COMMENT '参会人ID',
  `user_name` varchar(64) DEFAULT NULL COMMENT '姓名快照',
  `reply_status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/ACCEPTED/DECLINED',
  `reply_reason` varchar(500) DEFAULT NULL COMMENT '请假理由',
  `reply_time` datetime DEFAULT NULL COMMENT '回执时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_meeting_user` (`meeting_id`,`user_id`),
  KEY `idx_attendee_user` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='会议参会人与回执';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_meeting_attendee` WRITE;
/*!40000 ALTER TABLE `pm_meeting_attendee` DISABLE KEYS */;
INSERT INTO `pm_meeting_attendee` VALUES (1,1,3,'李四','PENDING',NULL,NULL),(2,1,2,'张项目经理','ACCEPTED',NULL,NULL),(3,1,4,'王五','PENDING',NULL,NULL);
/*!40000 ALTER TABLE `pm_meeting_attendee` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_meeting_minute`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_meeting_minute` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `meeting_id` bigint NOT NULL,
  `content` mediumtext COMMENT '会议内容',
  `resolution` mediumtext COMMENT '决议事项',
  `recorder_id` bigint DEFAULT NULL COMMENT '记录人ID',
  `recorder` varchar(64) DEFAULT NULL COMMENT '记录人姓名',
  `status` varchar(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PUBLISHED',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT NULL,
  `publish_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_minute_meeting` (`meeting_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='会议纪要';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_meeting_minute` WRITE;
/*!40000 ALTER TABLE `pm_meeting_minute` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_meeting_minute` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_meeting_todo`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_meeting_todo` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `meeting_id` bigint NOT NULL,
  `content` varchar(500) NOT NULL COMMENT '待办内容',
  `owner_id` bigint DEFAULT NULL COMMENT '负责人ID',
  `owner` varchar(64) DEFAULT NULL COMMENT '负责人姓名',
  `due_date` date DEFAULT NULL COMMENT '截止日期',
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/DONE/CANCELED',
  `task_id` bigint NOT NULL DEFAULT '0' COMMENT '转成任务后的任务ID，0=未转',
  `sort_no` int NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `done_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_todo_meeting` (`meeting_id`),
  KEY `idx_todo_owner` (`owner_id`),
  KEY `idx_todo_task` (`task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='会议待办';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_meeting_todo` WRITE;
/*!40000 ALTER TABLE `pm_meeting_todo` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_meeting_todo` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_mp_token`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_mp_token` (
  `token` char(64) NOT NULL COMMENT '登录令牌（32 字节随机数的 hex）',
  `user_id` bigint NOT NULL,
  `openid` varchar(64) NOT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `expire_time` datetime NOT NULL,
  `last_active` datetime DEFAULT NULL,
  PRIMARY KEY (`token`),
  KEY `idx_user` (`user_id`),
  KEY `idx_expire` (`expire_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='小程序登录态';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_mp_token` WRITE;
/*!40000 ALTER TABLE `pm_mp_token` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_mp_token` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_mp_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_mp_user` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '平台账号 pm_user.id',
  `openid` varchar(64) NOT NULL COMMENT '微信 openid',
  `unionid` varchar(64) DEFAULT NULL COMMENT '微信 unionid（有则存）',
  `nick_name` varchar(64) DEFAULT NULL COMMENT '微信昵称（仅展示用）',
  `avatar_url` varchar(255) DEFAULT NULL COMMENT '微信头像',
  `bind_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_openid` (`openid`),
  UNIQUE KEY `uk_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='小程序 openid 绑定';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_mp_user` WRITE;
/*!40000 ALTER TABLE `pm_mp_user` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_mp_user` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_notice`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_notice` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(255) NOT NULL,
  `content` varchar(4000) DEFAULT NULL,
  `notice_type` varchar(16) NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL/MEETING/UPDATE',
  `meeting_id` bigint NOT NULL DEFAULT '0' COMMENT '关联会议，0=不关联',
  `scope` varchar(16) NOT NULL DEFAULT 'ALL' COMMENT 'ALL/PROJECT/USERS',
  `project_id` bigint NOT NULL DEFAULT '0',
  `expire_time` datetime DEFAULT NULL,
  `publisher_id` bigint DEFAULT NULL,
  `publisher` varchar(64) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `del_flag` tinyint NOT NULL DEFAULT '0',
  `attach_name` varchar(255) DEFAULT NULL COMMENT '附件原始文件名',
  `attach_path` varchar(255) DEFAULT NULL COMMENT '附件相对路径',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公告';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_notice` WRITE;
/*!40000 ALTER TABLE `pm_notice` DISABLE KEYS */;
INSERT INTO `pm_notice` VALUES (1,'关于 11 月项目例会的通知','本周五 14:00 在三楼会议室召开项目例会，请各项目经理准备进度与风险清单。','NORMAL',0,'ALL',0,'2026-12-31 23:59:59',1,'系统管理员','2026-12-13 14:22:41',0,NULL,NULL),(2,'官网改版项目进入联调阶段','官网改版项目已完成页面开发 80%，下周起进入接口联调，请相关同学预留时间。','NORMAL',0,'PROJECT',1,'2026-12-31 23:59:59',2,'张项目经理','2026-12-13 14:22:41',0,NULL,NULL);
/*!40000 ALTER TABLE `pm_notice` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_notice_push`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_notice_push` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `notice_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `user_name` varchar(64) DEFAULT NULL,
  `channel` varchar(16) NOT NULL DEFAULT 'MP' COMMENT 'MP=小程序订阅消息',
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'SENT/FAILED',
  `detail` varchar(255) DEFAULT NULL,
  `retry_count` int NOT NULL DEFAULT '0',
  `push_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_notice_push` (`notice_id`,`user_id`),
  KEY `idx_push_status` (`notice_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公告推送记录';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_notice_push` WRITE;
/*!40000 ALTER TABLE `pm_notice_push` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_notice_push` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_notice_read`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_notice_read` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `notice_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `read_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `device` varchar(32) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_notice_user` (`notice_id`,`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公告签收';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_notice_read` WRITE;
/*!40000 ALTER TABLE `pm_notice_read` DISABLE KEYS */;
INSERT INTO `pm_notice_read` VALUES (1,1,3,'2026-11-14 09:12:00','PC');
/*!40000 ALTER TABLE `pm_notice_read` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_notice_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_notice_user` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `notice_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `user_name` varchar(64) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_notice_user` (`notice_id`,`user_id`),
  KEY `idx_notice_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公告指定接收人';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_notice_user` WRITE;
/*!40000 ALTER TABLE `pm_notice_user` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_notice_user` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_notice_view`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_notice_view` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `notice_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `view_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_notice_view` (`notice_id`,`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公告阅读记录';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_notice_view` WRITE;
/*!40000 ALTER TABLE `pm_notice_view` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_notice_view` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_project`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_project` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `project_no` varchar(64) NOT NULL COMMENT '项目编号 PM-年份-4位流水',
  `name` varchar(255) NOT NULL,
  `project_type` varchar(16) NOT NULL DEFAULT 'RND' COMMENT 'RND/BUILD/SERVICE/OTHER',
  `priority` varchar(8) NOT NULL DEFAULT 'MID' COMMENT 'HIGH/MID/LOW',
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/RUNNING/PAUSED/DONE/CANCELED/ARCHIVED',
  `start_date` date DEFAULT NULL,
  `end_date` date DEFAULT NULL,
  `owner_id` bigint DEFAULT NULL COMMENT '项目经理',
  `budget` decimal(12,2) NOT NULL DEFAULT '0.00',
  `dept_name` varchar(64) DEFAULT NULL,
  `description` varchar(1000) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `creator` varchar(64) DEFAULT NULL,
  `del_flag` tinyint NOT NULL DEFAULT '0',
  `actual_cost` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '实际已使用成本',
  `del_by` bigint DEFAULT NULL COMMENT '删除人',
  `del_time` datetime DEFAULT NULL COMMENT '删除时间',
  `status_before_archive` varchar(16) DEFAULT NULL COMMENT '归档前状态，恢复用',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_project_no` (`project_no`),
  KEY `idx_status` (`status`),
  KEY `idx_owner` (`owner_id`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_project` WRITE;
/*!40000 ALTER TABLE `pm_project` DISABLE KEYS */;
INSERT INTO `pm_project` VALUES (1,'PM-2026-0001','官网改版项目','RND','HIGH','RUNNING','2026-09-01','2026-12-31',2,200000.00,'研发部','官网视觉与信息架构重做，含 PC 与移动端','2026-12-13 14:22:41','张项目经理',0,0.00,NULL,NULL,NULL),(2,'PM-2026-0002','数据中心机房建设','BUILD','MID','RUNNING','2026-07-01','2026-11-30',2,800000.00,'基建部','二期机房扩容与配电改造','2026-12-13 14:22:41','张项目经理',0,0.00,NULL,NULL,NULL),(3,'PM-2026-0003','客户成功服务包','SERVICE','LOW','DONE','2026-03-01','2026-08-31',1,120000.00,'客户部','重点客户年度服务与巡检','2026-12-13 14:22:41','系统管理员',0,0.00,NULL,NULL,NULL),(4,'PM-2026-0004','移动端重构','RND','HIGH','PAUSED','2026-10-01','2027-02-28',2,300000.00,'研发部','App 与小程序统一技术栈，等待预算审批','2026-12-13 14:22:41','张项目经理',0,0.00,NULL,NULL,NULL),(5,'PM-2026-0005','年度审计支持','OTHER','MID','ARCHIVED','2026-01-01','2026-06-30',1,50000.00,'财务部','配合外部审计提供资料与访谈','2026-12-13 14:22:41','系统管理员',0,0.00,NULL,NULL,NULL);
/*!40000 ALTER TABLE `pm_project` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_project_member`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_project_member` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `project_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `role_code` varchar(16) NOT NULL DEFAULT 'MEMBER' COMMENT 'MANAGER/MEMBER/VIEWER',
  `join_date` date DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_project_user` (`project_id`,`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目成员';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_project_member` WRITE;
/*!40000 ALTER TABLE `pm_project_member` DISABLE KEYS */;
INSERT INTO `pm_project_member` VALUES (1,1,2,'MANAGER','2026-09-01'),(2,1,3,'MEMBER','2026-09-01'),(3,1,4,'VIEWER','2026-09-10'),(4,2,2,'MANAGER','2026-07-01'),(5,2,3,'MEMBER','2026-07-05'),(6,3,1,'MANAGER','2026-03-01'),(7,4,2,'MANAGER','2026-10-01'),(8,5,1,'MANAGER','2026-01-01');
/*!40000 ALTER TABLE `pm_project_member` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_project_status_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_project_status_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `project_id` bigint NOT NULL,
  `from_status` varchar(16) DEFAULT NULL,
  `to_status` varchar(16) NOT NULL,
  `reason` varchar(500) DEFAULT NULL,
  `operator_id` bigint DEFAULT NULL,
  `operator` varchar(64) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_project` (`project_id`),
  KEY `idx_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目状态变更记录';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_project_status_log` WRITE;
/*!40000 ALTER TABLE `pm_project_status_log` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_project_status_log` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_remind`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_remind` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `user_name` varchar(64) DEFAULT NULL,
  `type` varchar(16) NOT NULL DEFAULT 'WEEKLY' COMMENT 'WEEKLY/MEETING/TASK_DUE',
  `title` varchar(128) NOT NULL,
  `content` varchar(500) DEFAULT NULL,
  `target_url` varchar(255) DEFAULT NULL,
  `read_flag` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `wechat_status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'SENT/SKIPPED/FAILED',
  `wechat_detail` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_remind_user` (`user_id`,`read_flag`),
  KEY `idx_remind_type` (`type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内提醒';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_remind` WRITE;
/*!40000 ALTER TABLE `pm_remind` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_remind` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_task`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_task` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `project_id` bigint NOT NULL,
  `parent_id` bigint NOT NULL DEFAULT '0',
  `title` varchar(255) NOT NULL,
  `description` varchar(2000) DEFAULT NULL,
  `assignee_id` bigint DEFAULT NULL,
  `priority` varchar(8) NOT NULL DEFAULT 'MID',
  `status` varchar(16) NOT NULL DEFAULT 'TODO' COMMENT 'TODO/DOING/PAUSED/DONE/CANCELED',
  `progress` int NOT NULL DEFAULT '0',
  `start_date` date DEFAULT NULL,
  `due_date` date DEFAULT NULL,
  `estimate_hours` decimal(8,1) NOT NULL DEFAULT '0.0',
  `actual_hours` decimal(8,1) NOT NULL DEFAULT '0.0',
  `required_role` varchar(16) DEFAULT NULL COMMENT 'MANAGER/MEMBER',
  `required_skill` varchar(50) DEFAULT NULL COMMENT '主要技能',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT NULL,
  `creator` varchar(64) DEFAULT NULL,
  `del_flag` tinyint NOT NULL DEFAULT '0',
  `progress_mode` varchar(16) NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/CHECKLIST',
  `pause_reason` varchar(500) DEFAULT NULL COMMENT '暂停原因',
  `pause_time` datetime DEFAULT NULL COMMENT '暂停时间',
  `resume_time` datetime DEFAULT NULL COMMENT '恢复时间',
  `pause_status` varchar(16) DEFAULT NULL COMMENT '暂停前状态',
  `actual_start_date` date DEFAULT NULL COMMENT '实际开始',
  `actual_end_date` date DEFAULT NULL COMMENT '实际完成',
  `deviation_reason` varchar(500) DEFAULT NULL COMMENT '进度/工时偏差原因',
  PRIMARY KEY (`id`),
  KEY `idx_project` (`project_id`),
  KEY `idx_parent` (`parent_id`),
  KEY `idx_assignee` (`assignee_id`),
  KEY `idx_due` (`due_date`)
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_task` WRITE;
/*!40000 ALTER TABLE `pm_task` DISABLE KEYS */;
INSERT INTO `pm_task` (`id`, `project_id`, `parent_id`, `title`, `description`,
                       `assignee_id`, `priority`, `status`, `progress`, `start_date`, `due_date`,
                       `estimate_hours`, `actual_hours`, `required_role`, `required_skill`,
                       `create_time`, `update_time`, `creator`, `del_flag`) VALUES (1,1,0,'需求调研','访谈业务方，输出需求清单',3,'HIGH','DONE',100,'2026-09-01','2026-09-15',40.0,42.0,NULL,NULL,'2026-12-13 14:22:41',NULL,'张项目经理',0),(2,1,0,'原型设计','低保真 + 高保真原型',3,'HIGH','DONE',100,'2026-09-16','2026-10-07',60.0,58.0,NULL,NULL,'2026-12-13 14:22:41',NULL,'张项目经理',0),(3,1,0,'前端开发','首页、产品页、案例页',3,'HIGH','DOING',60,'2026-10-08','2026-11-30',120.0,80.0,NULL,NULL,'2026-12-13 14:22:41',NULL,'张项目经理',0),(4,1,0,'后端接口','CMS 接口与表单服务',2,'MID','DOING',40,'2026-10-15','2026-12-05',100.0,45.0,NULL,NULL,'2026-12-13 14:22:41',NULL,'张项目经理',0),(5,1,3,'页面开发','首页与产品页',3,'HIGH','DOING',70,'2026-10-08','2026-11-20',60.0,45.0,NULL,NULL,'2026-12-13 14:22:41',NULL,'张项目经理',0),(6,1,3,'组件库','按钮、表单、卡片组件',3,'MID','DOING',50,'2026-10-08','2026-11-15',40.0,20.0,NULL,NULL,'2026-12-13 14:22:41',NULL,'张项目经理',0),(7,1,0,'联调测试','接口联调与回归',2,'MID','TODO',0,'2026-12-06','2026-12-20',50.0,0.0,NULL,NULL,'2026-12-13 14:22:41',NULL,'张项目经理',0),(8,2,0,'土建施工','机房地面与隔断',3,'HIGH','DOING',50,'2026-07-01','2026-10-31',300.0,160.0,NULL,NULL,'2026-12-13 14:22:41',NULL,'张项目经理',0),(9,2,0,'设备采购','UPS、机柜与空调',2,'MID','TODO',0,'2026-11-01','2026-11-25',40.0,0.0,NULL,NULL,'2026-12-13 14:22:41',NULL,'张项目经理',0),(10,1,0,'上线发布','生产环境发布与回滚预案',2,'HIGH','TODO',0,'2026-12-21','2026-12-31',30.0,0.0,NULL,NULL,'2026-12-13 14:22:41',NULL,'张项目经理',0);
/*!40000 ALTER TABLE `pm_task` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_task_check`;
CREATE TABLE `pm_task_check` (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `task_id` bigint NOT NULL,
    `item` varchar(255) NOT NULL COMMENT '检查项内容',
    `done_flag` tinyint NOT NULL DEFAULT '0' COMMENT '0未完成 1已完成',
    `sort_no` int NOT NULL DEFAULT '0',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` datetime DEFAULT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_task_check_task` (`task_id`,`sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务检查项';
DROP TABLE IF EXISTS `pm_task_comment`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_task_comment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `user_name` varchar(64) DEFAULT NULL,
  `content` varchar(2000) NOT NULL,
  `parent_id` bigint NOT NULL DEFAULT '0' COMMENT '回复的评论ID，0=主楼',
  `attach_name` varchar(255) DEFAULT NULL,
  `attach_path` varchar(500) DEFAULT NULL COMMENT '相对上传目录',
  `attach_size` bigint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `del_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_tc_task` (`task_id`,`id`),
  KEY `idx_tc_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务评论';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_task_comment` WRITE;
/*!40000 ALTER TABLE `pm_task_comment` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_task_comment` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_task_comment_mention`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_task_comment_mention` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `comment_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `user_name` varchar(64) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tcm` (`comment_id`,`user_id`),
  KEY `idx_tcm_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务评论提及';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_task_comment_mention` WRITE;
/*!40000 ALTER TABLE `pm_task_comment_mention` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_task_comment_mention` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_task_dependency`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_task_dependency` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `project_id` bigint NOT NULL COMMENT '所属项目',
  `task_id` bigint NOT NULL COMMENT '后置任务',
  `pre_task_id` bigint NOT NULL COMMENT '前置任务',
  `dep_type` varchar(4) NOT NULL DEFAULT 'FS' COMMENT 'FS/SS/FF/SF',
  `lag_days` int NOT NULL DEFAULT '0' COMMENT '滞后天数',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `creator` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_task_pre` (`task_id`,`pre_task_id`),
  KEY `idx_dep_project` (`project_id`),
  KEY `idx_dep_pre` (`pre_task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务依赖关系';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_task_dependency` WRITE;
/*!40000 ALTER TABLE `pm_task_dependency` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_task_dependency` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_task_link`;
CREATE TABLE `pm_task_link` (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `task_id` bigint NOT NULL,
    `link_type` varchar(16) NOT NULL COMMENT 'DOC/ATTACHMENT/RISK/ISSUE',
    `ref_id` bigint NOT NULL DEFAULT '0' COMMENT '文档ID等，附件为0',
    `title` varchar(255) NOT NULL,
    `url` varchar(500) DEFAULT NULL COMMENT '附件相对路径或文档地址',
    `remark` varchar(500) DEFAULT NULL,
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `creator_id` bigint DEFAULT NULL,
    `creator` varchar(64) DEFAULT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_task_link_task` (`task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务关联文档/附件/风险/问题';
DROP TABLE IF EXISTS `pm_task_member`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_task_member` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `user_name` varchar(64) DEFAULT NULL,
  `role_code` varchar(16) NOT NULL DEFAULT 'MEMBER' COMMENT 'OWNER/MEMBER',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_task_user` (`task_id`,`user_id`),
  KEY `idx_member_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务参与人';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_task_member` WRITE;
/*!40000 ALTER TABLE `pm_task_member` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_task_member` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_task_status_log`;
CREATE TABLE `pm_task_status_log` (
        `id` bigint NOT NULL AUTO_INCREMENT,
        `task_id` bigint NOT NULL,
        `action` varchar(16) NOT NULL COMMENT 'STATUS/PAUSE/RESUME/PROGRESS/CHECK',
        `from_status` varchar(16) DEFAULT NULL,
        `to_status` varchar(16) DEFAULT NULL,
        `progress` int DEFAULT NULL,
        `reason` varchar(500) DEFAULT NULL,
        `operator_id` bigint DEFAULT NULL,
        `operator_name` varchar(64) DEFAULT NULL,
        `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
        PRIMARY KEY (`id`),
        KEY `idx_task_status_log_task` (`task_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务状态/进度变更日志';
DROP TABLE IF EXISTS `pm_todo`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_todo` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(255) NOT NULL COMMENT '待办标题',
  `content` varchar(1000) DEFAULT NULL,
  `project_id` bigint DEFAULT NULL COMMENT '关联项目，可空',
  `task_id` bigint DEFAULT NULL COMMENT '关联任务，可空',
  `from_user_id` bigint NOT NULL COMMENT '下发人',
  `from_user_name` varchar(64) DEFAULT NULL,
  `to_user_id` bigint NOT NULL COMMENT '接收人',
  `due_date` date DEFAULT NULL COMMENT '要求完成日期',
  `status` varchar(16) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/DONE',
  `finish_time` datetime DEFAULT NULL COMMENT '完成时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `del_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_to` (`to_user_id`,`status`),
  KEY `idx_from` (`from_user_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='待办事项';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_todo` WRITE;
/*!40000 ALTER TABLE `pm_todo` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_todo` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_user` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `login_id` varchar(64) NOT NULL COMMENT '登录账号',
  `user_name` varchar(64) NOT NULL COMMENT '姓名',
  `password` varchar(64) NOT NULL COMMENT 'md5(盐+密码)',
  `salt` varchar(32) NOT NULL,
  `role_code` varchar(16) NOT NULL DEFAULT 'MEMBER' COMMENT 'ADMIN/PM/MEMBER/VIEWER',
  `dept_name` varchar(64) DEFAULT NULL,
  `phone` varchar(32) DEFAULT NULL,
  `email` varchar(128) DEFAULT NULL,
  `status` varchar(16) NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL/DISABLED',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `creator` varchar(64) DEFAULT NULL,
  `del_flag` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_login_id` (`login_id`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_user` WRITE;
/*!40000 ALTER TABLE `pm_user` DISABLE KEYS */;
INSERT INTO `pm_user` VALUES (1,'admin','系统管理员','59d313268530c2f4b8e2bc1c98cfe74e','9f2c7a1b4e6d8035','ADMIN','信息中心','13800000001','admin@example.com','NORMAL','2026-12-13 14:22:41','system',0),(2,'pm','张项目经理','e87dc75aa7987df6b08b2b53381cb584','3b7e1d9c5a2f4068','PM','项目管理部','13800000002','pm@example.com','NORMAL','2026-12-13 14:22:41','system',0),(3,'member','李四','599c96f0abd6e9d8c1737cb086decf5d','6c1f8e3a9b5d2074','MEMBER','研发部','13800000003','member@example.com','NORMAL','2026-12-13 14:22:41','system',0),(4,'viewer','王五','6a08c8d70e09d5cc6300960b60b7ebae','a1b2c3d4e5f60718','VIEWER','客户成功部','13800000004','viewer@example.com','NORMAL','2026-12-13 14:22:41','system',0);
/*!40000 ALTER TABLE `pm_user` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_user_skill`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_user_skill` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `skill_name` varchar(50) NOT NULL,
  `skill_level` tinyint NOT NULL DEFAULT '3' COMMENT '1-5',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_skill` (`user_id`,`skill_name`),
  KEY `idx_skill_name` (`skill_name`)
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='成员技能';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_user_skill` WRITE;
/*!40000 ALTER TABLE `pm_user_skill` DISABLE KEYS */;
INSERT INTO `pm_user_skill` VALUES (1,1,'Java',4),(2,2,'Java',4),(4,2,'项目管理',5),(5,3,'前端',3),(6,3,'测试',3);
/*!40000 ALTER TABLE `pm_user_skill` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pm_weekly`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_weekly` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `project_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `week_no` varchar(16) NOT NULL COMMENT '如 2026-W46',
  `done_text` varchar(2000) DEFAULT NULL,
  `plan_text` varchar(2000) DEFAULT NULL,
  `issue_text` varchar(1000) DEFAULT NULL,
  `hours` decimal(6,1) NOT NULL DEFAULT '0.0',
  `progress` decimal(5,2) DEFAULT NULL COMMENT '本周累计完成度(%)，0~100，由填报人（组长）提供',
  `status` varchar(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/SUBMITTED/REVIEWED/REJECTED',
  `review` varchar(500) DEFAULT NULL COMMENT '审核评语（退回时必填理由）',
  `score` int DEFAULT NULL,
  `reviewer` varchar(64) DEFAULT NULL COMMENT '审核人',
  `review_time` datetime DEFAULT NULL,
  `attach_name` varchar(255) DEFAULT NULL COMMENT '附件原始文件名',
  `attach_path` varchar(500) DEFAULT NULL COMMENT '附件存储相对路径',
  `attach_size` bigint NOT NULL DEFAULT '0',
  `submit_time` datetime DEFAULT NULL,
  `withdraw_time` datetime DEFAULT NULL COMMENT '最近一次撤回时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_week` (`project_id`,`user_id`,`week_no`),
  KEY `idx_week` (`week_no`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目周报';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_weekly` WRITE;
/*!40000 ALTER TABLE `pm_weekly` DISABLE KEYS */;
INSERT INTO `pm_weekly` VALUES (1,1,3,'2026-W45','完成首页视觉稿与 3 个产品页切图；组件库完成按钮与表单。','完成案例页与组件库剩余组件。','设计稿变更两次，进度略延后。',38.0,NULL,'SUBMITTED',NULL,NULL,NULL,NULL,NULL,NULL,0,'2026-11-06 17:30:00',NULL,'2026-12-13 14:22:41'),(2,1,3,'2026-W46','完成首页改版与联调','推进上线','等接口',40.0,NULL,'DRAFT',NULL,NULL,NULL,NULL,NULL,NULL,0,NULL,NULL,'2026-12-13 14:22:41'),(3,1,2,'2026-W46','后端接口完成项目与任务模块。','完成周报与文档接口。','测试环境数据库不稳定。',36.0,NULL,'SUBMITTED',NULL,NULL,NULL,NULL,NULL,NULL,0,'2026-11-13 18:05:00',NULL,'2026-12-13 14:22:41'),(4,2,3,'2026-W45','土建完成 50%，配电进场。','完成机柜到货验收。','物业施工时间受限。',42.0,NULL,'SUBMITTED',NULL,NULL,NULL,NULL,NULL,NULL,0,'2026-11-06 16:40:00',NULL,'2026-12-13 14:22:41');
/*!40000 ALTER TABLE `pm_weekly` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;


-- PM-104：操作日志增加“结果”列（历史数据默认成功；登录失败记 FAILED/LOGIN_FAIL）
ALTER TABLE `pm_log`
    ADD COLUMN `result` VARCHAR(16) NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS/FAILED';

CREATE TABLE IF NOT EXISTS `pm_milestone` (
                                              `id` bigint NOT NULL AUTO_INCREMENT,
                                              `project_id` bigint NOT NULL,
                                              `name` varchar(255) NOT NULL COMMENT '里程碑名称',
    `description` varchar(2000) DEFAULT NULL,
    `acceptance` varchar(2000) DEFAULT NULL COMMENT '验收标准',
    `due_date` date DEFAULT NULL COMMENT '计划完成日期',
    `actual_date` date DEFAULT NULL COMMENT '实际完成日期',
    `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/REACHED/MISSED',
    `owner_id` bigint DEFAULT NULL,
    `warn_days` int NOT NULL DEFAULT '3' COMMENT '提前预警天数',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` datetime DEFAULT NULL,
    `creator` varchar(64) DEFAULT NULL,
    `del_flag` tinyint NOT NULL DEFAULT '0',
    PRIMARY KEY (`id`),
    KEY `idx_milestone_project` (`project_id`,`due_date`),
    KEY `idx_milestone_status` (`status`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目里程碑';

CREATE TABLE IF NOT EXISTS `pm_worklog` (
                                            `id` bigint NOT NULL AUTO_INCREMENT,
                                            `project_id` bigint NOT NULL,
                                            `task_id` bigint NOT NULL,
                                            `user_id` bigint NOT NULL,
                                            `user_name` varchar(64) DEFAULT NULL,
    `work_date` date NOT NULL,
    `hours` decimal(5,1) NOT NULL DEFAULT '0.0',
    `content` varchar(1000) DEFAULT NULL,
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` datetime DEFAULT NULL,
    `del_flag` tinyint NOT NULL DEFAULT '0',
    PRIMARY KEY (`id`),
    KEY `idx_worklog_task` (`task_id`,`work_date`),
    KEY `idx_worklog_project` (`project_id`,`work_date`),
    KEY `idx_worklog_user` (`user_id`,`work_date`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务工时记录';
-- 项目进度每日快照
CREATE TABLE IF NOT EXISTS `pm_progress_snapshot` (
                                                      `id` bigint NOT NULL AUTO_INCREMENT,
                                                      `project_id` bigint NOT NULL,
                                                      `snap_date` date NOT NULL,
                                                      `actual_progress` decimal(5,2) NOT NULL DEFAULT '0.00',
    `planned_progress` decimal(5,2) NOT NULL DEFAULT '0.00',
    `deviation` decimal(6,2) NOT NULL DEFAULT '0.00',
    `total_tasks` int NOT NULL DEFAULT '0',
    `done_tasks` int NOT NULL DEFAULT '0',
    `delayed_tasks` int NOT NULL DEFAULT '0',
    `total_hours` decimal(10,2) NOT NULL DEFAULT '0.00',
    `done_hours` decimal(10,2) NOT NULL DEFAULT '0.00',
    `remaining_hours` decimal(10,2) NOT NULL DEFAULT '0.00',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_progress_snapshot` (`project_id`,`snap_date`),
    KEY `idx_progress_snapshot_date` (`snap_date`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目进度每日快照';
-- ---------------------------------------------------------------------
-- 模块 19：账号与登录安全（PM-243 ~ PM-246）
-- ---------------------------------------------------------------------
ALTER TABLE `pm_user`
    ADD COLUMN `expire_time` datetime DEFAULT NULL COMMENT '账号有效期至（空=按安全策略默认）',
    ADD COLUMN `pwd_update_time` datetime DEFAULT NULL COMMENT '最近一次修改密码时间',
    ADD COLUMN `last_login_time` datetime DEFAULT NULL COMMENT '最近一次成功登录时间',
    ADD COLUMN `last_login_ip` varchar(64) DEFAULT NULL COMMENT '最近一次成功登录 IP',
    ADD COLUMN `last_login_location` varchar(128) DEFAULT NULL COMMENT '最近一次成功登录地点',
    ADD COLUMN `last_login_device` varchar(255) DEFAULT NULL COMMENT '最近一次成功登录设备';

UPDATE `pm_user` SET `pwd_update_time` = `create_time` WHERE `pwd_update_time` IS NULL;

CREATE TABLE IF NOT EXISTS `pm_security_policy` (
    `id` tinyint NOT NULL,
    `password_min_length` int NOT NULL DEFAULT '6' COMMENT '密码最小长度 6~64',
    `require_upper` tinyint NOT NULL DEFAULT '0' COMMENT '必须含大写字母',
    `require_lower` tinyint NOT NULL DEFAULT '0' COMMENT '必须含小写字母',
    `require_digit` tinyint NOT NULL DEFAULT '0' COMMENT '必须含数字',
    `require_special` tinyint NOT NULL DEFAULT '0' COMMENT '必须含特殊字符（非字母数字）',
    `password_expire_days` int NOT NULL DEFAULT '0' COMMENT '密码有效期（天），0=永不过期',
    `account_valid_days` int NOT NULL DEFAULT '0' COMMENT '账号默认有效期（天），0=永久',
    `login_whitelist` text COMMENT '登录白名单，每行一个 IP / 通配 / CIDR；空=不限制',
    `update_time` datetime DEFAULT NULL,
    `update_by` varchar(64) DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='账号与登录安全策略';

INSERT IGNORE INTO `pm_security_policy`
    (`id`, `password_min_length`, `require_upper`, `require_lower`, `require_digit`, `require_special`,
     `password_expire_days`, `account_valid_days`, `login_whitelist`, `update_time`, `update_by`)
VALUES (1, 6, 0, 0, 0, 0, 0, 0, '', NOW(), 'system');

CREATE TABLE IF NOT EXISTS `pm_login_log` (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `user_id` bigint NOT NULL DEFAULT '0' COMMENT '账号ID，账号不存在时为 0',
    `login_id` varchar(64) DEFAULT NULL COMMENT '尝试登录的账号',
    `user_name` varchar(64) DEFAULT NULL COMMENT '姓名',
    `login_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `login_ip` varchar(64) DEFAULT NULL,
    `location` varchar(128) DEFAULT NULL COMMENT '登录地点',
    `device` varchar(255) DEFAULT NULL COMMENT '设备摘要',
    `browser` varchar(64) DEFAULT NULL,
    `os` varchar(64) DEFAULT NULL,
    `user_agent` varchar(512) DEFAULT NULL,
    `session_id` varchar(128) DEFAULT NULL,
    `result` varchar(16) NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS/FAILED',
    `fail_reason` varchar(255) DEFAULT NULL,
    `remote_login` tinyint NOT NULL DEFAULT '0' COMMENT '1=与上次成功登录 IP 不同',
    `logout_time` datetime DEFAULT NULL,
    `logout_type` varchar(16) DEFAULT NULL COMMENT 'LOGOUT',
    PRIMARY KEY (`id`),
    KEY `idx_login_user` (`user_id`,`login_time`),
    KEY `idx_login_time` (`login_time`),
    KEY `idx_login_result` (`result`),
    KEY `idx_login_session` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='登录明细与会话';

CREATE TABLE IF NOT EXISTS `pm_security_audit` (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `operator_id` bigint NOT NULL DEFAULT '0',
    `operator_name` varchar(64) DEFAULT NULL,
    `action` varchar(32) NOT NULL COMMENT 'POLICY_UPDATE/ACCOUNT_EXPIRE/PASSWORD_CHANGE/RECEIPT_PRINT',
    `target` varchar(128) DEFAULT NULL,
    `before_value` text,
    `after_value` text,
    `detail` varchar(500) DEFAULT NULL,
    `ip` varchar(64) DEFAULT NULL,
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_audit_time` (`create_time`),
    KEY `idx_audit_action` (`action`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='账号与登录安全变更留痕';

DROP TABLE IF EXISTS `pm_defect`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_defect` (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `project_id` bigint NOT NULL COMMENT '所属项目ID',
    `title` varchar(200) NOT NULL COMMENT '缺陷标题',
    `description` text COMMENT '问题描述',
    `repro_steps` text NOT NULL COMMENT '复现步骤',
    `expected_result` varchar(1000) DEFAULT NULL COMMENT '期望结果',
    `actual_result` varchar(1000) DEFAULT NULL COMMENT '实际结果',
    `environment` varchar(500) DEFAULT NULL COMMENT '环境信息',
    `severity` varchar(16) NOT NULL DEFAULT 'MEDIUM' COMMENT 'LOW/MEDIUM/HIGH/CRITICAL',
    `status` varchar(16) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/IN_PROGRESS/FIXED/VERIFIED/CLOSED/REJECTED',
    `assignee_id` bigint DEFAULT NULL COMMENT '负责人ID',
    `assignee` varchar(64) DEFAULT NULL COMMENT '负责人',
    `fix_note` varchar(2000) DEFAULT NULL COMMENT '修复说明',
    `creator_id` bigint DEFAULT NULL COMMENT '提交人ID',
    `creator` varchar(64) DEFAULT NULL COMMENT '提交人',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` datetime DEFAULT NULL,
    `del_flag` tinyint NOT NULL DEFAULT '0',
    PRIMARY KEY (`id`),
    KEY `idx_defect_project` (`project_id`,`id`),
    KEY `idx_defect_status` (`status`),
    KEY `idx_defect_assignee` (`assignee_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='缺陷单';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_defect` WRITE;
/*!40000 ALTER TABLE `pm_defect` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_defect` ENABLE KEYS */;
UNLOCK TABLES;

DROP TABLE IF EXISTS `pm_defect_file`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pm_defect_file` (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `defect_id` bigint NOT NULL COMMENT '缺陷单ID',
    `file_name` varchar(255) NOT NULL COMMENT '原始文件名',
    `file_path` varchar(500) NOT NULL COMMENT '相对存储路径',
    `file_size` bigint NOT NULL DEFAULT '0' COMMENT '文件大小',
    `uploader_id` bigint DEFAULT NULL COMMENT '上传人ID',
    `uploader` varchar(64) DEFAULT NULL COMMENT '上传人',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `del_flag` tinyint NOT NULL DEFAULT '0',
    PRIMARY KEY (`id`),
    KEY `idx_defect_file_defect` (`defect_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='缺陷截图';
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pm_defect_file` WRITE;
/*!40000 ALTER TABLE `pm_defect_file` DISABLE KEYS */;
/*!40000 ALTER TABLE `pm_defect_file` ENABLE KEYS */;
UNLOCK TABLES;

-- ---------------------------------------------------------------------
-- 模块 20：数据权限与行级过滤（PM-247 ~ PM-253）
-- ---------------------------------------------------------------------
ALTER TABLE `pm_project`
    ADD COLUMN `region_name` varchar(64) DEFAULT NULL COMMENT '项目所属区域（模块20区域维度）',
    ADD KEY `idx_project_region` (`region_name`);

UPDATE `pm_project` SET `region_name` = '华东' WHERE `project_no` IN ('PM-2026-0001', 'PM-2026-0004', 'PM-2026-0005');
UPDATE `pm_project` SET `region_name` = '华北' WHERE `project_no` = 'PM-2026-0002';
UPDATE `pm_project` SET `region_name` = '华南' WHERE `project_no` = 'PM-2026-0003';

CREATE TABLE IF NOT EXISTS `pm_data_scope` (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `role_code` varchar(16) NOT NULL COMMENT 'ADMIN/PM/MEMBER/VIEWER',
    `dim_type` varchar(16) NOT NULL COMMENT 'DEPT/REGION/SELF/CUSTOM',
    `dim_value` varchar(1000) NOT NULL DEFAULT '' COMMENT '授权范围值',
    `effect_start` datetime DEFAULT NULL COMMENT '生效开始',
    `effect_end` datetime DEFAULT NULL COMMENT '生效结束',
    `remark` varchar(500) DEFAULT NULL,
    `creator` varchar(64) DEFAULT NULL,
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updater` varchar(64) DEFAULT NULL,
    `update_time` datetime DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_dim` (`role_code`,`dim_type`),
    KEY `idx_scope_effect` (`effect_start`,`effect_end`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='数据权限行级规则';

CREATE TABLE IF NOT EXISTS `pm_data_scope_field` (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `scope_id` bigint NOT NULL,
    `field_name` varchar(64) NOT NULL COMMENT '项目字段名',
    `mask_type` varchar(16) NOT NULL DEFAULT 'NONE' COMMENT 'NONE/MASK',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_scope_field` (`scope_id`,`field_name`),
    KEY `idx_field_scope` (`scope_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='数据权限可见字段';

CREATE TABLE IF NOT EXISTS `pm_data_scope_log` (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `scope_id` bigint NOT NULL DEFAULT '0',
    `action` varchar(32) NOT NULL COMMENT 'ADD/UPDATE/DELETE/PRINT',
    `target` varchar(128) DEFAULT NULL,
    `before_value` text,
    `after_value` text,
    `operator_id` bigint NOT NULL DEFAULT '0',
    `operator_name` varchar(64) DEFAULT NULL,
    `ip` varchar(64) DEFAULT NULL,
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_dslog_scope` (`scope_id`),
    KEY `idx_dslog_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='数据权限变更留痕';

CREATE TABLE IF NOT EXISTS `pm_data_scope_intercept` (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `user_id` bigint NOT NULL DEFAULT '0',
    `user_name` varchar(64) DEFAULT NULL,
    `role_code` varchar(16) DEFAULT NULL,
    `project_id` bigint NOT NULL DEFAULT '0',
    `action` varchar(16) NOT NULL DEFAULT 'VIEW' COMMENT 'VIEW/MANAGE',
    `detail` varchar(255) DEFAULT NULL,
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_intercept_role` (`role_code`,`create_time`),
    KEY `idx_intercept_user` (`user_id`,`create_time`),
    KEY `idx_intercept_project` (`project_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='数据权限越权拦截记录';

SET FOREIGN_KEY_CHECKS = 1;

