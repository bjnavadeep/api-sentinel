-- Run as a local MySQL administrator. Replace REPLACE_WITH_UNIQUE_PASSWORD
-- before executing. Set the same password privately in .env.
CREATE DATABASE IF NOT EXISTS api_sentinel CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'sentinel'@'localhost' IDENTIFIED BY 'REPLACE_WITH_UNIQUE_PASSWORD';
-- Schema creation/update is required by Hibernate; scope privileges to this database.
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES, DROP
ON api_sentinel.* TO 'sentinel'@'localhost';
