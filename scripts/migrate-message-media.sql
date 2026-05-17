-- Media attachments on WhatsApp messages
-- Run: mysql -u root -p wgms < scripts/migrate-message-media.sql

USE wgms;

ALTER TABLE messages
    ADD COLUMN has_media BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN media_type VARCHAR(30) NULL,
    ADD COLUMN media_mime VARCHAR(100) NULL,
    ADD COLUMN media_filename VARCHAR(255) NULL,
    ADD COLUMN media_stored_as VARCHAR(120) NULL;
