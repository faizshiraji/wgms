-- Phonebook: map WhatsApp numbers to agents, internal staff, or clients
-- Run: mysql -u root -p wgms < scripts/migrate-phonebook.sql

USE wgms;

CREATE TABLE IF NOT EXISTS phonebook_contacts (
    id VARCHAR(36) PRIMARY KEY,
    phone_number VARCHAR(20) NOT NULL,
    phone_suffix VARCHAR(10) NOT NULL,
    display_name VARCHAR(100) NULL,
    contact_type VARCHAR(20) NOT NULL DEFAULT 'UNKNOWN',
    is_internal BOOLEAN NOT NULL DEFAULT FALSE,
    agent_id VARCHAR(36) NULL,
    notes TEXT NULL,
    auto_discovered BOOLEAN NOT NULL DEFAULT FALSE,
    message_count INT NOT NULL DEFAULT 0,
    first_seen_at TIMESTAMP NULL,
    last_seen_at TIMESTAMP NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_phone_suffix (phone_suffix),
    INDEX idx_contact_type (contact_type),
    INDEX idx_is_internal (is_internal),
    FOREIGN KEY (agent_id) REFERENCES agents(id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS phonebook_group_sightings (
    id VARCHAR(36) PRIMARY KEY,
    contact_id VARCHAR(36) NOT NULL,
    group_id VARCHAR(36) NOT NULL,
    message_count INT NOT NULL DEFAULT 0,
    last_seen_at TIMESTAMP NULL,
    UNIQUE KEY uk_contact_group (contact_id, group_id),
    FOREIGN KEY (contact_id) REFERENCES phonebook_contacts(id) ON DELETE CASCADE,
    FOREIGN KEY (group_id) REFERENCES groups_tbl(id) ON DELETE CASCADE
);
