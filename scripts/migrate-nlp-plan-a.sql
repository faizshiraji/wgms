-- Plan A: rules + classical scoring + thread policy (no LLM)
-- Run: mysql -u root -p wgms < scripts/migrate-nlp-plan-a.sql

USE wgms;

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

-- Run each ALTER once; ignore errors if column already exists.
ALTER TABLE tickets ADD COLUMN suggest_resolve BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE tickets ADD COLUMN resolution_confidence DECIMAL(5,4) NULL;
ALTER TABLE tickets ADD COLUMN auto_resolved BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE tickets ADD COLUMN resolution_reason VARCHAR(500) NULL;
ALTER TABLE tickets ADD COLUMN source_message_id VARCHAR(36) NULL;

-- Align urgency with JPA Integer (fixes schema-validation if table was created with TINYINT)
ALTER TABLE message_analysis MODIFY COLUMN urgency INT NOT NULL DEFAULT 1;
