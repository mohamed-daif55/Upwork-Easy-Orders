ALTER TABLE audit_logs ADD COLUMN correlation_id VARCHAR(36);

CREATE INDEX idx_audit_logs_correlation ON audit_logs (correlation_id);
