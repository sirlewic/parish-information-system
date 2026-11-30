-- Run once against parish_is (MySQL on port 3307) BEFORE starting the app.
-- Only the SHA-256 of each token is stored, so a leaked table cannot be used to reset anyone's password.
USE parish_is;

CREATE TABLE password_reset_tokens (
  token_id    INT AUTO_INCREMENT PRIMARY KEY,
  user_id     INT NOT NULL,
  token_hash  CHAR(64) NOT NULL,
  purpose     ENUM('RESET','INVITE') NOT NULL,
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  expires_at  DATETIME NOT NULL,
  used_at     DATETIME NULL,
  UNIQUE KEY uq_prt_hash (token_hash),
  KEY idx_prt_user_created (user_id, created_at),
  CONSTRAINT fk_prt_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE
) ENGINE=InnoDB;
