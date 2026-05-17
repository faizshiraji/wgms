-- Watch specific WhatsApp numbers per monitoring card
-- Run: mysql -u root -p wgms < scripts/migrate-group-watch-numbers.sql

USE wgms;

CREATE TABLE IF NOT EXISTS group_watch_numbers (
    id VARCHAR(36) PRIMARY KEY,
    group_id VARCHAR(36) NOT NULL,
    phone_number VARCHAR(20) NOT NULL,
    label VARCHAR(80) NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (group_id) REFERENCES groups_tbl(id) ON DELETE CASCADE,
    UNIQUE KEY uk_group_phone (group_id, phone_number),
    INDEX idx_group_id (group_id)
);
