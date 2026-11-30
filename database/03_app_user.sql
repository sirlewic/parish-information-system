-- OPTIONAL. A database account with only the rights the application needs. Use it on a server; on your laptop root is fine.
-- Run as the MySQL admin user, after 01_schema.sql.
--
-- 1. Replace CHANGE_ME_LONG_RANDOM below with a long random password. Do not commit the edited file.
-- 2. Put the same password in PARISH_DB_PASSWORD and the name 'parish_app' in PARISH_DB_USER.
USE parish_is;

CREATE USER IF NOT EXISTS 'parish_app'@'localhost' IDENTIFIED BY 'CHANGE_ME_LONG_RANDOM';
GRANT SELECT, INSERT, UPDATE, DELETE ON parish_is.* TO 'parish_app'@'localhost';

-- The audit log is append-only for the app: it can read and add rows, never edit or delete them.
REVOKE UPDATE, DELETE ON parish_is.audit_log FROM 'parish_app'@'localhost';
FLUSH PRIVILEGES;

-- The app never needs CREATE or ALTER (ddl-auto=validate). Run schema changes as the admin user.
