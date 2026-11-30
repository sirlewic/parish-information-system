-- 006: two-step verification (TOTP authenticator app + one-time recovery codes).
-- Run as the MySQL admin user against parish_is BEFORE starting v9 (ddl-auto=validate will refuse otherwise).
USE parish_is;

ALTER TABLE users
  ADD COLUMN mfa_enabled   TINYINT(1)   NOT NULL DEFAULT 0 AFTER is_away,
  ADD COLUMN mfa_secret    VARCHAR(255) NULL AFTER mfa_enabled,      -- AES-GCM encrypted, never plain
  ADD COLUMN mfa_last_step BIGINT       NULL AFTER mfa_secret;       -- last accepted 30 s step; stops a code being reused

CREATE TABLE mfa_recovery_codes (
  code_id    INT AUTO_INCREMENT PRIMARY KEY,
  user_id    INT         NOT NULL,
  code_hash  VARCHAR(64) NOT NULL,                                   -- SHA-256 of the code; the code itself is shown once
  used_at    DATETIME    NULL,
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_mfa_code (user_id, code_hash),
  CONSTRAINT fk_mfa_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- LAST RESORT, run by whoever administers the database: the Secretary lost her phone AND her recovery codes.
-- She then enrols again at her next sign-in.
-- UPDATE users SET mfa_enabled=0, mfa_secret=NULL, mfa_last_step=NULL WHERE email='her@email';
-- DELETE FROM mfa_recovery_codes WHERE user_id=(SELECT user_id FROM users WHERE email='her@email');
