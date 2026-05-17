-- WGMS Database Initialization
-- WhatsApp Group Monitoring System
-- MIME BD / ThinkerHouse

SET NAMES utf8mb4;
SET CHARACTER SET utf8mb4;

-- ─── GROUPS ───
CREATE TABLE IF NOT EXISTS `groups` (
  `id`           VARCHAR(36)  NOT NULL PRIMARY KEY,
  `name`         VARCHAR(100) NOT NULL,
  `wa_group_id`  VARCHAR(100) UNIQUE,
  `description`  TEXT,
  `is_active`    TINYINT(1)   NOT NULL DEFAULT 1,
  `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ─── AGENTS ───
CREATE TABLE IF NOT EXISTS `agents` (
  `id`           VARCHAR(36)  NOT NULL PRIMARY KEY,
  `name`         VARCHAR(100) NOT NULL,
  `phone_number` VARCHAR(25)  UNIQUE,
  `email`        VARCHAR(150) UNIQUE,
  `password_hash` VARCHAR(255),
  `role`         ENUM('AGENT','MANAGER','ADMIN') NOT NULL DEFAULT 'AGENT',
  `is_active`    TINYINT(1)   NOT NULL DEFAULT 1,
  `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ─── AGENT GROUP MEMBERSHIP ───
CREATE TABLE IF NOT EXISTS `agent_groups` (
  `agent_id`  VARCHAR(36) NOT NULL,
  `group_id`  VARCHAR(36) NOT NULL,
  PRIMARY KEY (`agent_id`, `group_id`),
  FOREIGN KEY (`agent_id`) REFERENCES `agents`(`id`),
  FOREIGN KEY (`group_id`) REFERENCES `groups`(`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ─── MESSAGES ───
CREATE TABLE IF NOT EXISTS `messages` (
  `id`             VARCHAR(36)   NOT NULL PRIMARY KEY,
  `group_id`       VARCHAR(36)   NOT NULL,
  `agent_id`       VARCHAR(36)   NULL,
  `sender_raw`     VARCHAR(150)  NOT NULL,
  `is_agent`       TINYINT(1)    NOT NULL DEFAULT 0,
  `message_body`   TEXT          NOT NULL,
  `sent_at`        DATETIME      NOT NULL,
  `sentiment`      ENUM('POSITIVE','NEUTRAL','NEGATIVE','FRUSTRATED') DEFAULT 'NEUTRAL',
  `category`       VARCHAR(50)   DEFAULT 'GENERAL',
  `message_hash`   VARCHAR(64)   UNIQUE,
  `processed_at`   DATETIME,
  `created_at`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX `idx_group_sent` (`group_id`, `sent_at`),
  INDEX `idx_agent` (`agent_id`),
  FOREIGN KEY (`group_id`) REFERENCES `groups`(`id`),
  FOREIGN KEY (`agent_id`) REFERENCES `agents`(`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ─── TICKETS ───
CREATE TABLE IF NOT EXISTS `tickets` (
  `id`                   VARCHAR(36)   NOT NULL PRIMARY KEY,
  `group_id`             VARCHAR(36)   NOT NULL,
  `assigned_agent_id`    VARCHAR(36)   NULL,
  `client_identifier`    VARCHAR(150)  NOT NULL,
  `status`               ENUM('OPEN','IN_PROGRESS','RESOLVED','ESCALATED') NOT NULL DEFAULT 'OPEN',
  `priority`             ENUM('LOW','MEDIUM','HIGH','CRITICAL') NOT NULL DEFAULT 'MEDIUM',
  `category`             VARCHAR(50),
  `conversation_excerpt` TEXT,
  `response_time_mins`   INT           DEFAULT NULL,
  `internal_notes`       TEXT,
  `created_at`           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `resolved_at`          DATETIME      NULL,
  INDEX `idx_status` (`status`),
  INDEX `idx_group` (`group_id`),
  FOREIGN KEY (`group_id`) REFERENCES `groups`(`id`),
  FOREIGN KEY (`assigned_agent_id`) REFERENCES `agents`(`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ─── DAILY REPORTS ───
CREATE TABLE IF NOT EXISTS `daily_reports` (
  `id`                VARCHAR(36)    NOT NULL PRIMARY KEY,
  `report_date`       DATE           NOT NULL UNIQUE,
  `total_messages`    INT            DEFAULT 0,
  `total_tickets`     INT            DEFAULT 0,
  `resolved_tickets`  INT            DEFAULT 0,
  `escalated_tickets` INT            DEFAULT 0,
  `avg_response_mins` DECIMAL(6,2)   DEFAULT 0,
  `report_json`       JSON,
  `generated_at`      DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ─── SEED DATA ───
INSERT IGNORE INTO `agents` VALUES
  ('agt-001', 'Manager Admin', '+8801700000001', 'admin@mimebd.com',
   '$2a$12$LQv3c1yqBWVHxkd0LHAkCOYz6TiGiB.P8K2uH7MvVdwcGXmLHJvFy',
   'MANAGER', 1, NOW(), NOW()),
  ('agt-002', 'Rahim Support', '+8801700000002', 'rahim@mimebd.com',
   '$2a$12$LQv3c1yqBWVHxkd0LHAkCOYz6TiGiB.P8K2uH7MvVdwcGXmLHJvFy',
   'AGENT', 1, NOW(), NOW()),
  ('agt-003', 'Karim Support', '+8801700000003', 'karim@mimebd.com',
   '$2a$12$LQv3c1yqBWVHxkd0LHAkCOYz6TiGiB.P8K2uH7MvVdwcGXmLHJvFy',
   'AGENT', 1, NOW(), NOW()),
  ('agt-004', 'Nadia Support', '+8801700000004', 'nadia@mimebd.com',
   '$2a$12$LQv3c1yqBWVHxkd0LHAkCOYz6TiGiB.P8K2uH7MvVdwcGXmLHJvFy',
   'AGENT', 1, NOW(), NOW());

-- Default password for all seed users: admin123

INSERT IGNORE INTO `groups` VALUES
  ('grp-001', 'DhakaColo Support', 'wa-dhakacolo-001', 'Primary support group for DhakaColo clients', 1, NOW(), NOW()),
  ('grp-002', 'RaceOnline Technical', 'wa-raceonline-001', 'Technical support for RaceOnline', 1, NOW(), NOW()),
  ('grp-003', 'ATC VHD Support', 'wa-atcvhd-001', 'ATC VHD Bangladesh support channel', 1, NOW(), NOW()),
  ('grp-004', 'General Helpdesk', 'wa-general-001', 'General client helpdesk group', 1, NOW(), NOW());

INSERT IGNORE INTO `agent_groups` VALUES
  ('agt-002', 'grp-001'), ('agt-002', 'grp-002'),
  ('agt-003', 'grp-002'), ('agt-003', 'grp-003'),
  ('agt-004', 'grp-003'), ('agt-004', 'grp-004');
