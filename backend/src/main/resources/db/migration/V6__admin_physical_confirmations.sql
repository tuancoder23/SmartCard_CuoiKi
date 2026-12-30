-- Keep historical authorization links; new Admin confirmations do not create card proofs.
ALTER TABLE borrow_records MODIFY handover_authorization_id VARCHAR(36) NULL;
ALTER TABLE audit_logs
 ADD student_id VARCHAR(36),
 ADD equipment_id VARCHAR(36),
 ADD business_request_id VARCHAR(36),
 ADD before_state VARCHAR(500),
 ADD after_state VARCHAR(500),
 ADD note VARCHAR(1000);
