-- Local schema init for database `wgms` (run: mysql -u root -p wgms < scripts/init-wgms-schema.sql)
USE wgms;

CREATE TABLE IF NOT EXISTS groups_tbl (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    wa_group_id VARCHAR(50) UNIQUE,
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
    username VARCHAR(50) UNIQUE,
    password_hash VARCHAR(255),
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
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
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP NULL,
    FOREIGN KEY (group_id) REFERENCES groups_tbl(id),
    FOREIGN KEY (assigned_agent_id) REFERENCES agents(id),
    INDEX idx_status (status),
    INDEX idx_created_at (created_at)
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

INSERT IGNORE INTO groups_tbl (id, name, wa_group_id, is_active) VALUES
('grp-001', 'Technical Support - Primary', 'wa_grp_001', TRUE),
('grp-002', 'Billing & Accounts', 'wa_grp_002', TRUE),
('grp-003', 'Network Operations', 'wa_grp_003', TRUE),
('grp-004', 'Enterprise Clients', 'wa_grp_004', TRUE);

-- Default password for all seeded users: Admin@1234 (BCrypt strength 12)
INSERT IGNORE INTO agents (id, name, phone_number, role, username, password_hash, is_active) VALUES
('agt-000', 'System Manager', '+880000000000', 'manager', 'admin', '$2a$12$yvi.Sp08YWsQu8LgKUBwDezt43ekTm.V195TI/ec4PteGfTjgi3tm', TRUE),
('agt-001', 'Rahim Ahmed', '+8801711000001', 'agent', 'rahim', '$2a$12$yvi.Sp08YWsQu8LgKUBwDezt43ekTm.V195TI/ec4PteGfTjgi3tm', TRUE),
('agt-002', 'Karim Hossain', '+8801711000002', 'agent', 'karim', '$2a$12$yvi.Sp08YWsQu8LgKUBwDezt43ekTm.V195TI/ec4PteGfTjgi3tm', TRUE),
('agt-003', 'Nusrat Jahan', '+8801711000003', 'agent', 'nusrat', '$2a$12$yvi.Sp08YWsQu8LgKUBwDezt43ekTm.V195TI/ec4PteGfTjgi3tm', TRUE),
('agt-004', 'Sabbir Khan', '+8801711000004', 'agent', 'sabbir', '$2a$12$yvi.Sp08YWsQu8LgKUBwDezt43ekTm.V195TI/ec4PteGfTjgi3tm', TRUE);
