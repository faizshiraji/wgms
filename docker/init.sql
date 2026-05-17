-- WGMS full schema (fresh Docker MySQL install)
CREATE DATABASE IF NOT EXISTS wgms_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE wgms_db;

CREATE TABLE IF NOT EXISTS groups_tbl (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    wa_group_id VARCHAR(100) UNIQUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    is_active BOOLEAN DEFAULT TRUE,
    monitor_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    last_synced_at TIMESTAMP NULL
);

CREATE TABLE IF NOT EXISTS agents (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    phone_number VARCHAR(20) UNIQUE,
    role VARCHAR(50) NOT NULL DEFAULT 'agent',
    title VARCHAR(100) DEFAULT 'Technical Support',
    username VARCHAR(50) UNIQUE,
    password_hash VARCHAR(255),
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS agent_group_assignments (
    agent_id VARCHAR(36) NOT NULL,
    group_id VARCHAR(36) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (agent_id, group_id),
    FOREIGN KEY (agent_id) REFERENCES agents(id) ON DELETE CASCADE,
    FOREIGN KEY (group_id) REFERENCES groups_tbl(id) ON DELETE CASCADE
);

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

CREATE TABLE IF NOT EXISTS messages (
    id VARCHAR(36) PRIMARY KEY,
    group_id VARCHAR(36),
    sender_id VARCHAR(36),
    sender_raw VARCHAR(100) NOT NULL,
    is_agent BOOLEAN NOT NULL DEFAULT FALSE,
    message_body TEXT NOT NULL,
    sent_at TIMESTAMP NOT NULL,
    sentiment VARCHAR(20),
    category VARCHAR(50),
    message_hash VARCHAR(64) UNIQUE,
    has_media BOOLEAN NOT NULL DEFAULT FALSE,
    media_type VARCHAR(30) NULL,
    media_mime VARCHAR(100) NULL,
    media_filename VARCHAR(255) NULL,
    media_stored_as VARCHAR(120) NULL,
    processed_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (group_id) REFERENCES groups_tbl(id),
    FOREIGN KEY (sender_id) REFERENCES agents(id),
    INDEX idx_group_sent (group_id, sent_at),
    INDEX idx_sent_at (sent_at)
);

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

CREATE TABLE IF NOT EXISTS tickets (
    id VARCHAR(36) PRIMARY KEY,
    group_id VARCHAR(36),
    assigned_agent_id VARCHAR(36),
    client_identifier VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    priority VARCHAR(10) NOT NULL DEFAULT 'MEDIUM',
    category VARCHAR(50),
    conversation_excerpt TEXT,
    response_time_mins INT,
    suggest_resolve BOOLEAN NOT NULL DEFAULT FALSE,
    resolution_confidence DECIMAL(5,4) NULL,
    auto_resolved BOOLEAN NOT NULL DEFAULT FALSE,
    resolution_reason VARCHAR(500) NULL,
    source_message_id VARCHAR(36) NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP NULL,
    FOREIGN KEY (group_id) REFERENCES groups_tbl(id),
    FOREIGN KEY (assigned_agent_id) REFERENCES agents(id),
    INDEX idx_status (status),
    INDEX idx_created_at (created_at)
);

CREATE TABLE IF NOT EXISTS message_analysis (
    id VARCHAR(36) PRIMARY KEY,
    message_id VARCHAR(36) NOT NULL,
    intent VARCHAR(40) NOT NULL,
    urgency INT NOT NULL DEFAULT 1,
    ticket_worthy_score DECIMAL(5,4) NOT NULL,
    resolution_signal_score DECIMAL(5,4) NOT NULL,
    sentiment VARCHAR(20),
    category VARCHAR(50),
    model_version VARCHAR(20) NOT NULL DEFAULT 'plan-a-v1',
    decision_action VARCHAR(40),
    decision_reason VARCHAR(500),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_message_analysis (message_id),
    FOREIGN KEY (message_id) REFERENCES messages(id) ON DELETE CASCADE,
    INDEX idx_ticket_worthy (ticket_worthy_score),
    INDEX idx_resolution (resolution_signal_score)
);

CREATE TABLE IF NOT EXISTS analysis_feedback (
    id VARCHAR(36) PRIMARY KEY,
    ticket_id VARCHAR(36) NULL,
    message_id VARCHAR(36) NULL,
    feedback_type VARCHAR(40) NOT NULL,
    comment VARCHAR(500),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (ticket_id) REFERENCES tickets(id) ON DELETE SET NULL,
    FOREIGN KEY (message_id) REFERENCES messages(id) ON DELETE SET NULL,
    INDEX idx_feedback_type (feedback_type)
);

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

CREATE TABLE IF NOT EXISTS daily_reports (
    id VARCHAR(36) PRIMARY KEY,
    group_id VARCHAR(36),
    report_date DATE NOT NULL,
    total_messages INT DEFAULT 0,
    total_tickets INT DEFAULT 0,
    resolved_tickets INT DEFAULT 0,
    escalated_tickets INT DEFAULT 0,
    avg_response_mins DECIMAL(5,2) DEFAULT 0,
    report_json JSON,
    generated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (group_id) REFERENCES groups_tbl(id),
    UNIQUE KEY uk_report_date_group (report_date, group_id)
);

-- Default password for all seeded users: Admin@1234
INSERT IGNORE INTO agents (id, name, phone_number, role, title, username, password_hash, is_active) VALUES
('agt-000', 'System Manager', '+880000000000', 'manager', 'Manager', 'admin', '$2a$12$yvi.Sp08YWsQu8LgKUBwDezt43ekTm.V195TI/ec4PteGfTjgi3tm', TRUE),
('agt-001', 'Rahim Ahmed', '+8801711000001', 'agent', 'Technical Support', 'rahim', '$2a$12$yvi.Sp08YWsQu8LgKUBwDezt43ekTm.V195TI/ec4PteGfTjgi3tm', TRUE),
('agt-002', 'Karim Hossain', '+8801711000002', 'agent', 'Billing', 'karim', '$2a$12$yvi.Sp08YWsQu8LgKUBwDezt43ekTm.V195TI/ec4PteGfTjgi3tm', TRUE),
('agt-003', 'Nusrat Jahan', '+8801711000003', 'agent', 'Technical Support', 'nusrat', '$2a$12$yvi.Sp08YWsQu8LgKUBwDezt43ekTm.V195TI/ec4PteGfTjgi3tm', TRUE),
('agt-004', 'Sabbir Khan', '+8801711000004', 'agent', 'Billing', 'sabbir', '$2a$12$yvi.Sp08YWsQu8LgKUBwDezt43ekTm.V195TI/ec4PteGfTjgi3tm', TRUE);
