SELECT VERSION(), @@port, DATABASE(), @@session.time_zone;
SELECT installed_rank,version,description,success FROM flyway_schema_history ORDER BY installed_rank;
SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE() ORDER BY table_name;
SELECT student_id,COUNT(*) AS live_cards FROM smart_cards
WHERE status IN ('ISSUING','ISSUED_PENDING_VERIFICATION','ACTIVE','LOCKED')
GROUP BY student_id HAVING COUNT(*)>1;
SELECT equipment_id,COUNT(*) AS outstanding FROM borrow_records WHERE returned_at IS NULL GROUP BY equipment_id HAVING COUNT(*)>1;
SELECT request_id,COUNT(*) AS duplicate_records FROM borrow_records GROUP BY request_id HAVING COUNT(*)>1;
SELECT status,COUNT(*) AS cards FROM smart_cards GROUP BY status;
SELECT status,COUNT(*) AS requests FROM borrow_requests GROUP BY status;
SELECT payment_status,SUM(compensation_fee) AS total FROM violations GROUP BY payment_status;
-- Never SELECT password hashes, session hashes, raw challenges/signatures or full profiles for logs.
