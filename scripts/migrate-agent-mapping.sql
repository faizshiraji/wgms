-- Agent display title and group assignments (idempotent)
USE wgms;

-- If column already exists, skip this statement
ALTER TABLE agents ADD COLUMN title VARCHAR(100) DEFAULT 'Technical Support' AFTER role;

CREATE TABLE IF NOT EXISTS agent_group_assignments (
    agent_id VARCHAR(36) NOT NULL,
    group_id VARCHAR(36) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (agent_id, group_id),
    FOREIGN KEY (agent_id) REFERENCES agents(id) ON DELETE CASCADE,
    FOREIGN KEY (group_id) REFERENCES groups_tbl(id) ON DELETE CASCADE
);

-- Seed assignments for demo agents on monitored groups (safe no-op if groups missing)
INSERT IGNORE INTO agent_group_assignments (agent_id, group_id)
SELECT 'agt-001', g.id FROM groups_tbl g WHERE g.monitor_enabled = TRUE LIMIT 2;

UPDATE agents SET title = 'Technical Support' WHERE id = 'agt-001' AND (title IS NULL OR title = '');
UPDATE agents SET title = 'Billing' WHERE id = 'agt-002' AND (title IS NULL OR title = '');
UPDATE agents SET title = 'Technical Support' WHERE id = 'agt-003' AND (title IS NULL OR title = '');
UPDATE agents SET title = 'Billing' WHERE id = 'agt-004' AND (title IS NULL OR title = '');
