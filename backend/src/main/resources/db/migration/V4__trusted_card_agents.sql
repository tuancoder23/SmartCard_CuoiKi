-- Additive: retain legacy session-bound agents and all issuance data.
ALTER TABLE card_agents
 ADD device_id VARCHAR(36) UNIQUE,
 ADD agent_name VARCHAR(100),
 ADD device_public_key VARCHAR(200),
 ADD registered_by VARCHAR(36),
 ADD registered_at DATETIME(6),
 ADD credential_expires_at DATETIME(6),
 ADD revoked_at DATETIME(6),
 ADD revoked_by VARCHAR(36),
 ADD challenge_nonce VARCHAR(43),
 ADD challenge_expires_at DATETIME(6),
 ADD challenge_window DATETIME(6),
 ADD challenge_count INT NOT NULL DEFAULT 0;
ALTER TABLE card_agent_jobs ADD admin_session_id VARCHAR(36);
UPDATE card_agent_jobs j JOIN card_agents a ON j.agent_id=a.id SET j.admin_session_id=a.admin_session_id;
ALTER TABLE card_agent_jobs MODIFY admin_session_id VARCHAR(36) NOT NULL,
 ADD CONSTRAINT fk_agent_job_operator FOREIGN KEY(admin_session_id) REFERENCES auth_sessions(id);
