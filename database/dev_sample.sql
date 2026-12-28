-- Optional development-only equipment, never run automatically in production.
-- No login accounts, passwords, PINs, public-key identities or student profiles.
INSERT INTO equipment_categories(id,row_version,created_at,updated_at,category_name,description,status)
VALUES ('00000000-0000-4000-8000-000000000001',0,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6),'Development laptops','Optional development fixture','ACTIVE')
ON DUPLICATE KEY UPDATE id=id;
INSERT INTO equipment(id,row_version,created_at,updated_at,equipment_code,category_id,name,description,serial_number,replacement_value,physical_condition,status)
VALUES ('00000000-0000-4000-8000-000000000002',0,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6),'DEV-LAPTOP-001','00000000-0000-4000-8000-000000000001','Development laptop','Optional fixture','DEV-SERIAL-001',5000000.00,'GOOD','AVAILABLE')
ON DUPLICATE KEY UPDATE id=id;
