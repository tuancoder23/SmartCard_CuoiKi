-- First create these accounts in Workbench Users and Privileges with strong locally-entered passwords.
-- Adjust the host to the application host; avoid '%' on a standalone development installation.
GRANT SELECT, INSERT, UPDATE, DELETE ON smartcard_equipment_management.* TO 'smartcard_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES ON smartcard_equipment_management.* TO 'smartcard_migrator'@'localhost';
-- Use separate test credentials in shared/CI environments. No global or DROP privilege is needed.
