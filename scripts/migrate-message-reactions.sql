-- Emoji reactions on WhatsApp messages (e.g. thumbs up on a video)
-- Run: mysql -u root -p wgms < scripts/migrate-message-reactions.sql

USE wgms;

CREATE TABLE IF NOT EXISTS message_reactions (
    id VARCHAR(36) PRIMARY KEY,
    message_id VARCHAR(36) NOT NULL,
    group_id VARCHAR(36) NOT NULL,
    parent_message_hash VARCHAR(64) NOT NULL,
    reaction_hash VARCHAR(64) NOT NULL,
    reactor_raw VARCHAR(100) NOT NULL,
    emoji VARCHAR(32) NOT NULL,
    reacted_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_reaction_hash (reaction_hash),
    INDEX idx_message_id (message_id),
    INDEX idx_parent_hash (parent_message_hash),
    FOREIGN KEY (message_id) REFERENCES messages(id) ON DELETE CASCADE,
    FOREIGN KEY (group_id) REFERENCES groups_tbl(id) ON DELETE CASCADE
);
