-- WhatsApp monitoring migration (safe to re-run in MySQL Workbench)
-- Skips steps that are already applied.
USE wgms;

-- groups_tbl: monitor_enabled
SET @sql = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA = 'wgms' AND TABLE_NAME = 'groups_tbl' AND COLUMN_NAME = 'monitor_enabled') = 0,
  'ALTER TABLE groups_tbl ADD COLUMN monitor_enabled BOOLEAN NOT NULL DEFAULT FALSE',
  'SELECT ''groups_tbl.monitor_enabled already exists'' AS info'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- groups_tbl: last_synced_at
SET @sql = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA = 'wgms' AND TABLE_NAME = 'groups_tbl' AND COLUMN_NAME = 'last_synced_at') = 0,
  'ALTER TABLE groups_tbl ADD COLUMN last_synced_at TIMESTAMP NULL',
  'SELECT ''groups_tbl.last_synced_at already exists'' AS info'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- daily_reports: group_id
SET @sql = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA = 'wgms' AND TABLE_NAME = 'daily_reports' AND COLUMN_NAME = 'group_id') = 0,
  'ALTER TABLE daily_reports ADD COLUMN group_id VARCHAR(36) NULL',
  'SELECT ''daily_reports.group_id already exists'' AS info'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- daily_reports: foreign key
SET @sql = IF(
  (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
   WHERE TABLE_SCHEMA = 'wgms' AND TABLE_NAME = 'daily_reports' AND CONSTRAINT_NAME = 'fk_daily_reports_group') = 0,
  'ALTER TABLE daily_reports ADD CONSTRAINT fk_daily_reports_group FOREIGN KEY (group_id) REFERENCES groups_tbl(id)',
  'SELECT ''fk_daily_reports_group already exists'' AS info'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- daily_reports: drop old unique on report_date only (if present)
SET @sql = IF(
  (SELECT COUNT(*) FROM information_schema.STATISTICS
   WHERE TABLE_SCHEMA = 'wgms' AND TABLE_NAME = 'daily_reports' AND INDEX_NAME = 'report_date' AND NON_UNIQUE = 0) > 0,
  'ALTER TABLE daily_reports DROP INDEX report_date',
  'SELECT ''report_date unique index already removed'' AS info'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- daily_reports: per-group unique index
SET @sql = IF(
  (SELECT COUNT(*) FROM information_schema.STATISTICS
   WHERE TABLE_SCHEMA = 'wgms' AND TABLE_NAME = 'daily_reports' AND INDEX_NAME = 'uk_report_date_group') = 0,
  'ALTER TABLE daily_reports ADD UNIQUE KEY uk_report_date_group (report_date, group_id)',
  'SELECT ''uk_report_date_group already exists'' AS info'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SELECT 'WhatsApp migration complete.' AS status;
