-- CodeHub 存量库升级脚本：v2.1.0 引入的字段/类型变更
-- schema.sql 用 CREATE TABLE IF NOT EXISTS，旧库不会自动获得新列，
-- 需在旧库上手动执行本脚本一次。全部操作幂等，可安全重复执行。
-- 用法（本机 MySQL 5.7）：
--   "C:\Program Files\MySQL\MySQL Server 5.7\bin\mysql.exe" -uroot -p codehub < db/migration/v2.1.0-upgrade.sql

-- 1) pr_comment.side：行评版本锚定（OLD=删除行旧行号 / NEW=新行新行号）
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.COLUMNS
         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pr_comment' AND COLUMN_NAME = 'side'),
  'SELECT ''pr_comment.side 已存在，跳过''',
  'ALTER TABLE pr_comment ADD COLUMN side VARCHAR(10) DEFAULT NULL COMMENT ''行级评论:OLD删除行(旧行号)/NEW新行(新行号)'' AFTER file_path'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2) repo.deleted：由 TINYINT 改为 BIGINT，删除时写入自身 id 以避免同名多次删除撞唯一键
SET @sql := IF(
  (SELECT DATA_TYPE FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'repo' AND COLUMN_NAME = 'deleted') = 'bigint',
  'SELECT ''repo.deleted 已是 BIGINT，跳过''',
  'ALTER TABLE repo MODIFY COLUMN deleted BIGINT NOT NULL DEFAULT 0 COMMENT ''0未删除,删除时写入自身id避免同名唯一键冲突'''
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3) agent_task 表（AI 评审/教练审计）：旧库可能整表缺失，随 schema.sql 补建
CREATE TABLE IF NOT EXISTS agent_task (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  repo_id BIGINT DEFAULT NULL,
  pr_id BIGINT DEFAULT NULL,
  trigger_user_id BIGINT NOT NULL,
  scene VARCHAR(30) NOT NULL DEFAULT 'PR_REVIEW',
  model VARCHAR(100) DEFAULT NULL,
  status VARCHAR(20) NOT NULL COMMENT 'RUNNING/DONE/FAILED',
  steps INT NOT NULL DEFAULT 0,
  prompt_tokens INT NOT NULL DEFAULT 0,
  completion_tokens INT NOT NULL DEFAULT 0,
  result_comment_id BIGINT DEFAULT NULL,
  error VARCHAR(1000) DEFAULT NULL,
  trace MEDIUMTEXT COMMENT 'JSON步骤轨迹',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  finished_at DATETIME DEFAULT NULL,
  KEY idx_pr (pr_id),
  KEY idx_repo (repo_id)
) ENGINE=InnoDB COMMENT='AI Agent任务审计';
