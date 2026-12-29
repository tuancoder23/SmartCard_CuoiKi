CREATE TABLE card_agents (
 id VARCHAR(36) PRIMARY KEY, row_version BIGINT NOT NULL,
 created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
 admin_session_id VARCHAR(36) NOT NULL, pair_hash VARCHAR(64) NOT NULL UNIQUE,
 token_hash VARCHAR(64) UNIQUE, expires_at DATETIME(6) NOT NULL,
 paired_at DATETIME(6), last_seen_at DATETIME(6), readers_json VARCHAR(6000),
 CONSTRAINT fk_agent_session FOREIGN KEY(admin_session_id) REFERENCES auth_sessions(id)
);
CREATE TABLE card_agent_jobs (
 id VARCHAR(36) PRIMARY KEY, row_version BIGINT NOT NULL,
 created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
 agent_id VARCHAR(36) NOT NULL, request_id VARCHAR(36) NOT NULL UNIQUE,
 operation VARCHAR(32) NOT NULL, target_id VARCHAR(36), reader VARCHAR(250) NOT NULL,
 status VARCHAR(32) NOT NULL, stage VARCHAR(60) NOT NULL, expires_at DATETIME(6) NOT NULL,
 nonce_hash VARCHAR(64), card_label VARCHAR(18), fingerprint VARCHAR(64),
 public_key VARCHAR(1500), result_json VARCHAR(6000),
 CONSTRAINT fk_job_agent FOREIGN KEY(agent_id) REFERENCES card_agents(id),
 INDEX ix_agent_jobs(agent_id,status,created_at)
);
