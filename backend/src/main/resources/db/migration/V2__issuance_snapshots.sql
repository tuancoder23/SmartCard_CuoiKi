ALTER TABLE card_issuance_sessions
  ADD COLUMN profile_tlv LONGBLOB NULL,
  ADD COLUMN photo LONGBLOB NULL,
  ADD COLUMN photo_content_type VARCHAR(80) NULL;
