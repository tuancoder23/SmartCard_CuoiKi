-- MySQL 8.x, UTC timestamps. No DROP/CASCADE and no credentials.

CREATE TABLE admin_users (
  id VARCHAR(36) PRIMARY KEY,
  row_version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  username VARCHAR(80) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  full_name VARCHAR(160) NOT NULL,
  status VARCHAR(40) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE students (
  id VARCHAR(36) PRIMARY KEY,
  row_version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  student_code VARCHAR(40) NOT NULL,
  full_name VARCHAR(160) NOT NULL,
  date_of_birth DATE NOT NULL,
  gender VARCHAR(20) NOT NULL,
  class_name VARCHAR(80) NOT NULL,
  faculty VARCHAR(160) NOT NULL,
  email VARCHAR(160) NOT NULL,
  phone_number VARCHAR(40) NOT NULL,
  photo LONGBLOB NULL,
  photo_content_type VARCHAR(80) NULL,
  profile_version BIGINT NOT NULL,
  status VARCHAR(40) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE smart_cards (
  id VARCHAR(36) PRIMARY KEY,
  row_version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  card_id VARCHAR(18) NOT NULL,
  student_id VARCHAR(36) NOT NULL,
  public_key LONGBLOB NULL,
  public_key_fingerprint VARCHAR(64) NULL,
  key_algorithm VARCHAR(40) NOT NULL,
  applet_aid VARCHAR(32) NOT NULL,
  status VARCHAR(40) NOT NULL,
  synced_profile_version BIGINT NOT NULL,
  issued_at DATETIME(6) NULL,
  activated_at DATETIME(6) NULL,
  expired_at DATETIME(6) NULL,
  blocked_at DATETIME(6) NULL,
  blocked_reason VARCHAR(500) NULL,
  revoked_at DATETIME(6) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE card_issuance_sessions (
  id VARCHAR(36) PRIMARY KEY,
  row_version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  card_id VARCHAR(36) NOT NULL,
  student_id VARCHAR(36) NOT NULL,
  initiated_by VARCHAR(36) NOT NULL,
  status VARCHAR(40) NOT NULL,
  expires_at DATETIME(6) NOT NULL,
  completed_at DATETIME(6) NULL,
  failure_reason VARCHAR(500) NULL,
  profile_version BIGINT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE auth_sessions (
  id VARCHAR(36) PRIMARY KEY,
  row_version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  principal_type VARCHAR(20) NOT NULL,
  principal_id VARCHAR(36) NOT NULL,
  card_id VARCHAR(36) NULL,
  token_hash VARCHAR(64) NOT NULL,
  expires_at DATETIME(6) NOT NULL,
  revoked_at DATETIME(6) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE auth_challenges (
  id VARCHAR(36) PRIMARY KEY,
  row_version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  card_id VARCHAR(36) NOT NULL,
  session_id VARCHAR(36) NULL,
  challenge LONGBLOB NOT NULL,
  purpose VARCHAR(40) NOT NULL,
  transaction_context VARCHAR(6000) NULL,
  payload_hash VARCHAR(64) NOT NULL,
  status VARCHAR(40) NOT NULL,
  expires_at DATETIME(6) NOT NULL,
  consumed_at DATETIME(6) NULL,
  signature LONGBLOB NULL,
  result_id VARCHAR(36) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE equipment_categories (
  id VARCHAR(36) PRIMARY KEY,
  row_version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  category_name VARCHAR(120) NOT NULL,
  description VARCHAR(1000) NULL,
  status VARCHAR(40) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE equipment (
  id VARCHAR(36) PRIMARY KEY,
  row_version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  equipment_code VARCHAR(60) NOT NULL,
  category_id VARCHAR(36) NOT NULL,
  name VARCHAR(160) NOT NULL,
  description VARCHAR(2000) NULL,
  serial_number VARCHAR(120) NOT NULL,
  replacement_value DECIMAL(14,2) NOT NULL,
  physical_condition VARCHAR(40) NOT NULL,
  status VARCHAR(40) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE borrow_requests (
  id VARCHAR(36) PRIMARY KEY,
  row_version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  student_id VARCHAR(36) NOT NULL,
  card_id VARCHAR(36) NOT NULL,
  equipment_id VARCHAR(36) NOT NULL,
  authorization_challenge_id VARCHAR(36) NOT NULL,
  reason VARCHAR(1000) NOT NULL,
  expected_borrow_at DATETIME(6) NOT NULL,
  expected_return_at DATETIME(6) NOT NULL,
  requested_at DATETIME(6) NOT NULL,
  status VARCHAR(40) NOT NULL,
  approved_by VARCHAR(36) NULL,
  approved_at DATETIME(6) NULL,
  rejection_reason VARCHAR(500) NULL,
  reservation_expires_at DATETIME(6) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE borrow_records (
  id VARCHAR(36) PRIMARY KEY,
  row_version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  request_id VARCHAR(36) NOT NULL,
  student_id VARCHAR(36) NOT NULL,
  equipment_id VARCHAR(36) NOT NULL,
  handover_authorization_id VARCHAR(36) NOT NULL,
  borrowed_at DATETIME(6) NOT NULL,
  due_at DATETIME(6) NOT NULL,
  returned_at DATETIME(6) NULL,
  condition_before VARCHAR(40) NOT NULL,
  condition_after VARCHAR(40) NULL,
  status VARCHAR(40) NOT NULL,
  delivered_by VARCHAR(36) NOT NULL,
  received_by VARCHAR(36) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE return_requests (
  id VARCHAR(36) PRIMARY KEY,
  row_version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  borrow_id VARCHAR(36) NOT NULL,
  authorization_challenge_id VARCHAR(36) NULL,
  requested_at DATETIME(6) NOT NULL,
  status VARCHAR(40) NOT NULL,
  inspected_condition VARCHAR(40) NULL,
  inspected_by VARCHAR(36) NULL,
  inspected_at DATETIME(6) NULL,
  note VARCHAR(1000) NULL,
  exceptional BIT(1) NOT NULL,
  exception_reason VARCHAR(1000) NULL,
  confirmation_authorization_id VARCHAR(36) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE violations (
  id VARCHAR(36) PRIMARY KEY,
  row_version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  borrow_id VARCHAR(36) NOT NULL,
  violation_type VARCHAR(40) NOT NULL,
  description VARCHAR(1000) NOT NULL,
  overdue_days BIGINT NOT NULL,
  compensation_fee DECIMAL(14,2) NOT NULL,
  applied_rate DECIMAL(14,2) NOT NULL,
  payment_status VARCHAR(40) NOT NULL,
  created_by VARCHAR(36) NOT NULL,
  paid_at DATETIME(6) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE audit_logs (
  id VARCHAR(36) PRIMARY KEY,
  row_version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  actor_type VARCHAR(20) NOT NULL,
  actor_id VARCHAR(36) NOT NULL,
  action VARCHAR(100) NOT NULL,
  entity_type VARCHAR(80) NOT NULL,
  entity_id VARCHAR(36) NOT NULL,
  result VARCHAR(40) NOT NULL,
  request_id VARCHAR(36) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE card_daily_sequences (sequence_date DATE PRIMARY KEY, last_sequence INT NOT NULL, updated_at DATETIME(6) NOT NULL) ENGINE=InnoDB;

CREATE TABLE system_settings (setting_key VARCHAR(80) PRIMARY KEY, setting_value VARCHAR(1000) NOT NULL, description VARCHAR(1000) NOT NULL, updated_at DATETIME(6) NOT NULL) ENGINE=InnoDB;

CREATE TABLE auth_login_limits (bucket_key VARCHAR(64) PRIMARY KEY, attempts INT NOT NULL, window_start DATETIME(6) NOT NULL) ENGINE=InnoDB;

ALTER TABLE admin_users ADD CONSTRAINT uq_admin_username UNIQUE(username);

ALTER TABLE students ADD CONSTRAINT uq_student_code UNIQUE(student_code);

ALTER TABLE smart_cards ADD CONSTRAINT uq_card_label UNIQUE(card_id), ADD CONSTRAINT uq_card_key UNIQUE(public_key_fingerprint), ADD COLUMN live_student_id VARCHAR(36) GENERATED ALWAYS AS (CASE WHEN status IN ('ISSUING','ISSUED_PENDING_VERIFICATION','ACTIVE','LOCKED') THEN student_id ELSE NULL END) STORED, ADD CONSTRAINT uq_live_card_per_student UNIQUE(live_student_id);

ALTER TABLE auth_sessions ADD CONSTRAINT uq_token_hash UNIQUE(token_hash), ADD INDEX ix_sessions_card(card_id,revoked_at);

ALTER TABLE auth_challenges ADD INDEX ix_challenges_card_status(card_id,status), ADD INDEX ix_challenges_expiration(expires_at);

ALTER TABLE equipment_categories ADD CONSTRAINT uq_category_name UNIQUE(category_name);

ALTER TABLE equipment ADD CONSTRAINT uq_equipment_code UNIQUE(equipment_code), ADD CONSTRAINT uq_equipment_serial UNIQUE(serial_number), ADD INDEX ix_equipment_status(status);

ALTER TABLE borrow_requests ADD COLUMN live_student_equipment VARCHAR(73) GENERATED ALWAYS AS (CASE WHEN status IN ('PENDING','APPROVED') THEN CONCAT(student_id,':',equipment_id) ELSE NULL END) STORED, ADD CONSTRAINT uq_live_request UNIQUE(live_student_equipment), ADD CONSTRAINT uq_borrow_auth UNIQUE(authorization_challenge_id), ADD INDEX ix_reservations(status,reservation_expires_at);

ALTER TABLE borrow_records ADD CONSTRAINT uq_borrow_request UNIQUE(request_id), ADD COLUMN live_equipment_id VARCHAR(36) GENERATED ALWAYS AS (CASE WHEN returned_at IS NULL THEN equipment_id ELSE NULL END) STORED, ADD CONSTRAINT uq_borrowed_equipment UNIQUE(live_equipment_id), ADD INDEX ix_student_due(student_id,returned_at,due_at);

ALTER TABLE return_requests ADD COLUMN live_borrow_id VARCHAR(36) GENERATED ALWAYS AS (CASE WHEN status='PENDING' THEN borrow_id ELSE NULL END) STORED, ADD CONSTRAINT uq_open_return UNIQUE(live_borrow_id);

ALTER TABLE violations ADD CONSTRAINT uq_violation_type UNIQUE(borrow_id,violation_type), ADD INDEX ix_unpaid(payment_status);

ALTER TABLE audit_logs ADD INDEX ix_audit_time(created_at), ADD INDEX ix_audit_actor(actor_type,actor_id);

ALTER TABLE smart_cards ADD CONSTRAINT fk_smart_cards_student_id FOREIGN KEY (student_id) REFERENCES students(id);

ALTER TABLE card_issuance_sessions ADD CONSTRAINT fk_card_issuance_sessions_card_id FOREIGN KEY (card_id) REFERENCES smart_cards(id);

ALTER TABLE card_issuance_sessions ADD CONSTRAINT fk_card_issuance_sessions_student_id FOREIGN KEY (student_id) REFERENCES students(id);

ALTER TABLE card_issuance_sessions ADD CONSTRAINT fk_card_issuance_sessions_initiated_by FOREIGN KEY (initiated_by) REFERENCES admin_users(id);

ALTER TABLE auth_sessions ADD CONSTRAINT fk_auth_sessions_card_id FOREIGN KEY (card_id) REFERENCES smart_cards(id);

ALTER TABLE auth_challenges ADD CONSTRAINT fk_auth_challenges_card_id FOREIGN KEY (card_id) REFERENCES smart_cards(id);

ALTER TABLE auth_challenges ADD CONSTRAINT fk_auth_challenges_session_id FOREIGN KEY (session_id) REFERENCES auth_sessions(id);

ALTER TABLE equipment ADD CONSTRAINT fk_equipment_category_id FOREIGN KEY (category_id) REFERENCES equipment_categories(id);

ALTER TABLE borrow_requests ADD CONSTRAINT fk_borrow_requests_student_id FOREIGN KEY (student_id) REFERENCES students(id);

ALTER TABLE borrow_requests ADD CONSTRAINT fk_borrow_requests_card_id FOREIGN KEY (card_id) REFERENCES smart_cards(id);

ALTER TABLE borrow_requests ADD CONSTRAINT fk_borrow_requests_equipment_id FOREIGN KEY (equipment_id) REFERENCES equipment(id);

ALTER TABLE borrow_requests ADD CONSTRAINT fk_borrow_requests_authorization_challenge_id FOREIGN KEY (authorization_challenge_id) REFERENCES auth_challenges(id);

ALTER TABLE borrow_requests ADD CONSTRAINT fk_borrow_requests_approved_by FOREIGN KEY (approved_by) REFERENCES admin_users(id);

ALTER TABLE borrow_records ADD CONSTRAINT fk_borrow_records_request_id FOREIGN KEY (request_id) REFERENCES borrow_requests(id);

ALTER TABLE borrow_records ADD CONSTRAINT fk_borrow_records_student_id FOREIGN KEY (student_id) REFERENCES students(id);

ALTER TABLE borrow_records ADD CONSTRAINT fk_borrow_records_equipment_id FOREIGN KEY (equipment_id) REFERENCES equipment(id);

ALTER TABLE borrow_records ADD CONSTRAINT fk_borrow_records_handover_authorization_id FOREIGN KEY (handover_authorization_id) REFERENCES auth_challenges(id);

ALTER TABLE borrow_records ADD CONSTRAINT fk_borrow_records_delivered_by FOREIGN KEY (delivered_by) REFERENCES admin_users(id);

ALTER TABLE borrow_records ADD CONSTRAINT fk_borrow_records_received_by FOREIGN KEY (received_by) REFERENCES admin_users(id);

ALTER TABLE return_requests ADD CONSTRAINT fk_return_requests_borrow_id FOREIGN KEY (borrow_id) REFERENCES borrow_records(id);

ALTER TABLE return_requests ADD CONSTRAINT fk_return_requests_authorization_challenge_id FOREIGN KEY (authorization_challenge_id) REFERENCES auth_challenges(id);

ALTER TABLE return_requests ADD CONSTRAINT fk_return_requests_inspected_by FOREIGN KEY (inspected_by) REFERENCES admin_users(id);

ALTER TABLE return_requests ADD CONSTRAINT fk_return_requests_confirmation_authorization_id FOREIGN KEY (confirmation_authorization_id) REFERENCES auth_challenges(id);

ALTER TABLE violations ADD CONSTRAINT fk_violations_borrow_id FOREIGN KEY (borrow_id) REFERENCES borrow_records(id);

ALTER TABLE violations ADD CONSTRAINT fk_violations_created_by FOREIGN KEY (created_by) REFERENCES admin_users(id);

INSERT INTO system_settings VALUES ('max_borrowed','3','Development policy; configure before deployment',UTC_TIMESTAMP(6));

INSERT INTO system_settings VALUES ('max_borrow_days','7','Development policy; configure before deployment',UTC_TIMESTAMP(6));

INSERT INTO system_settings VALUES ('reservation_minutes','60','Development policy; configure before deployment',UTC_TIMESTAMP(6));

INSERT INTO system_settings VALUES ('challenge_seconds','120','Development policy; configure before deployment',UTC_TIMESTAMP(6));

INSERT INTO system_settings VALUES ('session_minutes','60','Development policy; configure before deployment',UTC_TIMESTAMP(6));

INSERT INTO system_settings VALUES ('issuance_minutes','30','Development policy; configure before deployment',UTC_TIMESTAMP(6));

INSERT INTO system_settings VALUES ('card_valid_days','365','Development policy; configure before deployment',UTC_TIMESTAMP(6));

INSERT INTO system_settings VALUES ('overdue_daily_fee','10000.00','Development policy; configure before deployment',UTC_TIMESTAMP(6));

INSERT INTO system_settings VALUES ('loss_multiplier','1.00','Development policy; configure before deployment',UTC_TIMESTAMP(6));

INSERT INTO system_settings VALUES ('login_attempts','5','Development policy; configure before deployment',UTC_TIMESTAMP(6));

INSERT INTO system_settings VALUES ('login_window_minutes','5','Development policy; configure before deployment',UTC_TIMESTAMP(6));
