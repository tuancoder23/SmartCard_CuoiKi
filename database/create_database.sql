-- Run with a database administrator; creates only project-owned schemas.
CREATE DATABASE IF NOT EXISTS smartcard_equipment_management
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS smartcard_equipment_management_test
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
-- Flyway owns tables. Do not manually import a second copy of the migrations.
