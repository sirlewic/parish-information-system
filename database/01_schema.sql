-- Parish IS: the complete database, ready for a brand-new MySQL 8 server.
--
-- Run order:   01_schema.sql   then   02_seed_demo.sql   (and optionally 03_app_user.sql).
-- To start again from nothing, run 00_reset.sql first. That DELETES the whole parish_is database.
--
-- This file already contains everything that used to be split across schema.sql and patches 001, 002, 006 and 007,
-- so a new database needs no patches. The application uses spring.jpa.hibernate.ddl-auto=validate:
-- it never changes the schema, and it refuses to start if this file and the entity classes disagree.
-- Keep the two in step: when you add a column to an entity, add it here (and write a script in patches/ for databases that already exist).
--
-- Uploaded files are NOT stored in the database. Rows hold file_path, size and a SHA-256; the files live in the uploads folder.

CREATE DATABASE IF NOT EXISTS parish_is
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE parish_is;

-- 1. Users
CREATE TABLE users (
  user_id       INT AUTO_INCREMENT PRIMARY KEY,
  full_name     VARCHAR(100) NOT NULL,
  email         VARCHAR(100) NOT NULL UNIQUE,
  phone         VARCHAR(20)  NULL,
  password_hash VARCHAR(255) NOT NULL,
  role          ENUM('CONGREGANT','VICAR','CURATE','SECRETARY',
                     'PRAISE_TEAM','MEDIA_TEAM','IT_ADMIN') NOT NULL DEFAULT 'CONGREGANT',
  is_verified   BOOLEAN NOT NULL DEFAULT FALSE,
  is_away       BOOLEAN NOT NULL DEFAULT FALSE,
  mfa_enabled   TINYINT(1)   NOT NULL DEFAULT 0,
  mfa_secret    VARCHAR(255) NULL,            -- AES-GCM encrypted, never plain
  mfa_last_step BIGINT       NULL,            -- last accepted 30 s step; stops a code being reused
  status        ENUM('ACTIVE','SUSPENDED') NOT NULL DEFAULT 'ACTIVE',
  created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 2. Services, readings, songs, sermons, suggestions
CREATE TABLE services (
  service_id      INT AUTO_INCREMENT PRIMARY KEY,
  service_date    DATE NOT NULL,
  start_time      TIME NOT NULL,
  service_type    VARCHAR(50)  NOT NULL,
  title           VARCHAR(150) NOT NULL,
  liturgical_name VARCHAR(100) NULL,
  collect_of_day  TEXT NULL,
  status          ENUM('DRAFT','PUBLISHED') NOT NULL DEFAULT 'DRAFT',
  reopened_until     DATETIME NULL,           -- while in the future, the Vicar has reopened a locked service
  run_sheet_taken_at DATETIME NULL,
  run_sheet_taken_by INT      NULL,
  created_by      INT NOT NULL,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_services_date (service_date),
  FOREIGN KEY (created_by) REFERENCES users(user_id)
);

CREATE TABLE scripture_readings (
  reading_id     INT AUTO_INCREMENT PRIMARY KEY,
  service_id     INT NOT NULL,
  reading_label  VARCHAR(30)  NOT NULL,
  book_reference VARCHAR(100) NOT NULL,
  sequence_no    INT NOT NULL DEFAULT 1,
  FOREIGN KEY (service_id) REFERENCES services(service_id) ON DELETE CASCADE
);

CREATE TABLE service_songs (
  song_id      INT AUTO_INCREMENT PRIMARY KEY,
  service_id   INT NOT NULL,
  song_title   VARCHAR(150) NOT NULL,
  hymn_number  VARCHAR(20)  NULL,
  service_slot VARCHAR(50)  NOT NULL,
  sequence_no  INT NOT NULL DEFAULT 1,
  entered_by   INT NOT NULL,
  FOREIGN KEY (service_id) REFERENCES services(service_id) ON DELETE CASCADE,
  FOREIGN KEY (entered_by) REFERENCES users(user_id)
);

CREATE TABLE sermons (
  sermon_id      INT AUTO_INCREMENT PRIMARY KEY,
  service_id     INT NOT NULL UNIQUE,
  sermon_title   VARCHAR(150) NOT NULL,
  preacher       VARCHAR(100) NULL,
  notes          TEXT NULL,
  notes_added_by INT NOT NULL,
  updated_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  FOREIGN KEY (service_id)     REFERENCES services(service_id) ON DELETE CASCADE,
  FOREIGN KEY (notes_added_by) REFERENCES users(user_id)
);

CREATE TABLE sermon_suggestions (
  suggestion_id   INT AUTO_INCREMENT PRIMARY KEY,
  sermon_id       INT NOT NULL,
  user_id         INT NOT NULL,
  suggestion_text TEXT NOT NULL,
  status          ENUM('PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'PENDING',
  reviewed_by     INT NULL,
  submitted_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  reviewed_at     DATETIME NULL,
  FOREIGN KEY (sermon_id)   REFERENCES sermons(sermon_id) ON DELETE CASCADE,
  FOREIGN KEY (user_id)     REFERENCES users(user_id),
  FOREIGN KEY (reviewed_by) REFERENCES users(user_id)
);

-- 3. Notices and personal notes (notice image: file on disk or bucket, metadata here)
CREATE TABLE notices (
  notice_id           INT AUTO_INCREMENT PRIMARY KEY,
  title               VARCHAR(150) NOT NULL,
  body                TEXT NULL,
  image_path          VARCHAR(255) NULL,
  image_original_name VARCHAR(150) NULL,
  image_size          INT UNSIGNED NULL,
  visibility          ENUM('PUBLIC','MEMBERS_ONLY','STAFF_ONLY') NOT NULL DEFAULT 'PUBLIC',
  start_date          DATE NOT NULL,
  end_date            DATE NOT NULL,
  posted_by           INT NOT NULL,
  created_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT chk_notice_dates CHECK (end_date >= start_date),
  FOREIGN KEY (posted_by) REFERENCES users(user_id)
);

CREATE TABLE personal_notes (
  note_id    INT AUTO_INCREMENT PRIMARY KEY,
  user_id    INT NOT NULL,
  service_id INT NULL,
  note_text  TEXT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  FOREIGN KEY (user_id)    REFERENCES users(user_id) ON DELETE CASCADE,
  FOREIGN KEY (service_id) REFERENCES services(service_id) ON DELETE SET NULL
);

-- 4. Sacramental records
CREATE TABLE baptism_records (
  baptism_id           INT AUTO_INCREMENT PRIMARY KEY,
  register_no          VARCHAR(30)  NOT NULL UNIQUE,
  full_name            VARCHAR(120) NOT NULL,
  date_of_birth        DATE NOT NULL,
  baptism_date         DATE NOT NULL,
  father_name          VARCHAR(100) NULL,
  mother_name          VARCHAR(100) NULL,
  officiating_minister VARCHAR(100) NOT NULL,
  recorded_by          INT NOT NULL,
  created_at           DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (recorded_by) REFERENCES users(user_id)
);

CREATE TABLE sacrament_sponsors (
  sponsor_id            INT AUTO_INCREMENT PRIMARY KEY,
  baptism_id            INT NOT NULL,
  full_name             VARCHAR(120) NOT NULL,
  role                  ENUM('GODPARENT','ADULT_SPONSOR') NOT NULL DEFAULT 'GODPARENT',
  sequence_no           INT NOT NULL DEFAULT 1,
  eligibility_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
  FOREIGN KEY (baptism_id) REFERENCES baptism_records(baptism_id) ON DELETE CASCADE
);

CREATE TABLE confirmation_records (
  confirmation_id    INT AUTO_INCREMENT PRIMARY KEY,
  register_no        VARCHAR(30)  NOT NULL UNIQUE,
  baptism_id         INT NULL,
  baptism_date       DATE NULL,
  baptism_parish     VARCHAR(120) NULL,
  full_name          VARCHAR(120) NOT NULL,
  date_of_birth      DATE NULL,
  confirmation_date  DATE NOT NULL,
  officiating_bishop VARCHAR(100) NOT NULL,
  recorded_by        INT NOT NULL,
  created_at         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (baptism_id)  REFERENCES baptism_records(baptism_id) ON DELETE SET NULL,
  FOREIGN KEY (recorded_by) REFERENCES users(user_id)
);

-- 5. Certificates. Files are NOT stored here: file_path is a relative path or
-- bucket key such as 'templates/2026/<uuid>.pdf'. The app saves the file, then the row.
CREATE TABLE certificate_templates (
  template_id      INT AUTO_INCREMENT PRIMARY KEY,
  template_name    VARCHAR(100) NOT NULL,
  certificate_type ENUM('BAPTISM','CONFIRMATION') NOT NULL,
  version          VARCHAR(10) NOT NULL DEFAULT 'v1',
  status           ENUM('PENDING','APPROVED','RETIRED') NOT NULL DEFAULT 'PENDING',
  file_path        VARCHAR(255) NOT NULL,
  original_name    VARCHAR(150) NOT NULL,
  file_type        ENUM('PDF','JPG','PNG') NOT NULL,
  file_size        INT UNSIGNED NOT NULL,
  sha256           CHAR(64) NOT NULL,
  uploaded_by      INT NOT NULL,
  uploaded_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  approved_by      INT NULL,
  approved_at      DATETIME NULL,
  UNIQUE KEY uq_template (certificate_type, template_name, version),
  UNIQUE KEY uq_template_file (file_path),
  CONSTRAINT chk_template_size CHECK (file_size <= 5242880),
  FOREIGN KEY (uploaded_by) REFERENCES users(user_id),
  FOREIGN KEY (approved_by) REFERENCES users(user_id)
);

CREATE TABLE issuance_periods (
  period_id        INT AUTO_INCREMENT PRIMARY KEY,
  period_name      VARCHAR(100) NOT NULL,
  certificate_type ENUM('BAPTISM','CONFIRMATION') NOT NULL,
  template_id      INT NOT NULL,
  start_date       DATE NOT NULL,
  end_date         DATE NOT NULL,
  opened_by        INT NOT NULL,
  template_changes INT NOT NULL DEFAULT 0,
  CONSTRAINT chk_period_dates CHECK (end_date >= start_date),
  FOREIGN KEY (template_id) REFERENCES certificate_templates(template_id),
  FOREIGN KEY (opened_by)   REFERENCES users(user_id)
);

-- No ON DELETE actions on baptism_id / confirmation_id: MySQL does not allow them
-- on columns used in a CHECK constraint.
CREATE TABLE certificates (
  certificate_id   INT AUTO_INCREMENT PRIMARY KEY,
  certificate_no   VARCHAR(30) NOT NULL UNIQUE,
  certificate_type ENUM('BAPTISM','CONFIRMATION') NOT NULL,
  period_id        INT NOT NULL,
  baptism_id       INT NULL,
  confirmation_id  INT NULL,
  status           ENUM('PENDING','AUTHORISED','PRINTED','ISSUED') NOT NULL DEFAULT 'PENDING',
  authorised_by    INT NULL,
  authorised_at    DATETIME NULL,
  printed_by       INT NULL,
  printed_at       DATETIME NULL,
  print_count      INT NOT NULL DEFAULT 0,
  issued_at        DATETIME NULL,
  CONSTRAINT chk_certificate_source CHECK (
    (certificate_type = 'BAPTISM'      AND baptism_id IS NOT NULL AND confirmation_id IS NULL) OR
    (certificate_type = 'CONFIRMATION' AND confirmation_id IS NOT NULL AND baptism_id IS NULL)),
  FOREIGN KEY (period_id)       REFERENCES issuance_periods(period_id),
  FOREIGN KEY (baptism_id)      REFERENCES baptism_records(baptism_id),
  FOREIGN KEY (confirmation_id) REFERENCES confirmation_records(confirmation_id),
  FOREIGN KEY (authorised_by)   REFERENCES users(user_id),
  FOREIGN KEY (printed_by)      REFERENCES users(user_id)
);

CREATE TABLE certificate_documents (
  document_id    INT AUTO_INCREMENT PRIMARY KEY,
  certificate_id INT NOT NULL,
  doc_type       ENUM('SUPPORTING','FINAL_COPY') NOT NULL,
  description    VARCHAR(255) NULL,
  file_path      VARCHAR(255) NOT NULL,
  original_name  VARCHAR(150) NOT NULL,
  file_type      ENUM('PDF','JPG','PNG') NOT NULL,
  file_size      INT UNSIGNED NOT NULL,
  sha256         CHAR(64) NOT NULL,
  version_no     INT NOT NULL DEFAULT 1,
  uploaded_by    INT NOT NULL,
  uploaded_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_document_version (certificate_id, doc_type, version_no),
  UNIQUE KEY uq_document_file (file_path),
  CONSTRAINT chk_document_size CHECK (file_size <= 5242880),
  FOREIGN KEY (certificate_id) REFERENCES certificates(certificate_id),
  FOREIGN KEY (uploaded_by)    REFERENCES users(user_id)
);

-- 6. Finance (church totals only, never per person)
CREATE TABLE weekly_collections (
  collection_id   INT AUTO_INCREMENT PRIMARY KEY,
  week_start_date DATE NOT NULL UNIQUE,
  total_amount    DECIMAL(12,2) NOT NULL,
  notes           VARCHAR(255) NULL,
  recorded_by     INT NOT NULL,
  recorded_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT chk_collection_amount CHECK (total_amount >= 0),
  FOREIGN KEY (recorded_by) REFERENCES users(user_id)
);

CREATE TABLE expense_categories (
  category_id   INT AUTO_INCREMENT PRIMARY KEY,
  category_name VARCHAR(80) NOT NULL UNIQUE
);

CREATE TABLE spending_records (
  spending_id INT AUTO_INCREMENT PRIMARY KEY,
  category_id INT NOT NULL,
  spend_date  DATE NOT NULL,
  description VARCHAR(255) NULL,
  amount      DECIMAL(12,2) NOT NULL,
  payee       VARCHAR(100) NULL,
  voucher_ref VARCHAR(50)  NULL,
  recorded_by INT NOT NULL,
  recorded_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT chk_spending_amount CHECK (amount > 0),
  FOREIGN KEY (category_id) REFERENCES expense_categories(category_id),
  FOREIGN KEY (recorded_by) REFERENCES users(user_id)
);

-- 7. Audit log
-- user_id = who did it. affected_user_id = whose account or record it concerns.
-- module = area of the system (set by the app). Never store password hashes or
-- personal note text in old_value / new_value. Personal notes are not audited.
CREATE TABLE audit_log (
  log_id           INT AUTO_INCREMENT PRIMARY KEY,
  user_id          INT NULL,
  affected_user_id INT NULL,
  module           ENUM('ACCOUNTS','SERVICES','SERMONS','NOTICES','SACRAMENTS',
                        'CERTIFICATES','FINANCE','SECURITY','SYSTEM') NOT NULL,
  action           ENUM('CREATE','UPDATE','DELETE','APPROVE','REJECT','UPLOAD',
                        'PRINT','LOGIN','LOGOUT','LOGIN_FAILED') NOT NULL,
  table_name       VARCHAR(50) NULL,
  record_id        INT NULL,
  old_value        JSON NULL,
  new_value        JSON NULL,
  description      VARCHAR(255) NULL,
  ip_address       VARCHAR(45) NULL,
  created_at       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_audit_actor    (user_id, created_at),
  INDEX idx_audit_affected (affected_user_id, created_at),
  INDEX idx_audit_module   (module, created_at),
  INDEX idx_audit_table    (table_name, record_id),
  FOREIGN KEY (user_id)          REFERENCES users(user_id) ON DELETE SET NULL,
  FOREIGN KEY (affected_user_id) REFERENCES users(user_id) ON DELETE SET NULL
);

CREATE TABLE audit_role_scope (
  role   ENUM('CONGREGANT','VICAR','CURATE','SECRETARY',
              'PRAISE_TEAM','MEDIA_TEAM','IT_ADMIN') NOT NULL,
  module ENUM('ACCOUNTS','SERVICES','SERMONS','NOTICES','SACRAMENTS',
              'CERTIFICATES','FINANCE','SECURITY','SYSTEM') NOT NULL,
  PRIMARY KEY (role, module)
);

-- 8. Account security tables (formerly patches 001 and 006)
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

CREATE TABLE mfa_recovery_codes (
  code_id    INT AUTO_INCREMENT PRIMARY KEY,
  user_id    INT         NOT NULL,
  code_hash  VARCHAR(64) NOT NULL,                                   -- SHA-256 of the code; the code itself is shown once
  used_at    DATETIME    NULL,
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_mfa_code (user_id, code_hash),
  CONSTRAINT fk_mfa_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 9. Service templates (formerly patch 002)
CREATE TABLE service_templates (
  template_id    INT AUTO_INCREMENT PRIMARY KEY,
  template_name  VARCHAR(100) NOT NULL,
  service_type   VARCHAR(50)  NOT NULL,
  start_time     TIME         NOT NULL,
  title          VARCHAR(150) NOT NULL,
  created_by     INT          NOT NULL,
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_template_name (template_name),
  KEY idx_tpl_created_by (created_by),
  CONSTRAINT fk_tpl_user FOREIGN KEY (created_by) REFERENCES users (user_id)
) ENGINE=InnoDB;

CREATE TABLE service_template_slots (
  slot_id      INT AUTO_INCREMENT PRIMARY KEY,
  template_id  INT NOT NULL,
  slot_kind    ENUM('READING','SONG') NOT NULL,
  slot_label   VARCHAR(50) NOT NULL,
  sequence_no  INT NOT NULL,
  KEY idx_slot_template (template_id, slot_kind, sequence_no),
  CONSTRAINT fk_slot_tpl FOREIGN KEY (template_id) REFERENCES service_templates (template_id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 10. Starter data the application needs in every installation
INSERT INTO expense_categories (category_name) VALUES
  ('Salaries and allowances'),('Utilities'),('Maintenance and repairs'),('Mission and outreach'),
  ('Diocesan contributions'),('Worship supplies'),('Administration'),('Other');

-- Who sees which audit modules. The Vicar always sees everything (handled in code), so there is no Vicar row.
-- IT_ADMIN sees technical modules only; record content is withheld from that role in code as well.
INSERT INTO audit_role_scope (role, module) VALUES
  ('CURATE','SERVICES'),('CURATE','SERMONS'),('CURATE','NOTICES'),('CURATE','SACRAMENTS'),('CURATE','CERTIFICATES'),
  ('SECRETARY','ACCOUNTS'),('SECRETARY','NOTICES'),('SECRETARY','SACRAMENTS'),('SECRETARY','CERTIFICATES'),('SECRETARY','FINANCE'),
  ('IT_ADMIN','SECURITY'),('IT_ADMIN','SYSTEM'),('IT_ADMIN','ACCOUNTS'),
  ('MEDIA_TEAM','SERVICES'),('MEDIA_TEAM','NOTICES'),
  ('PRAISE_TEAM','SERVICES'),('PRAISE_TEAM','SERMONS');

-- 11. Read-only views for the IT Admin (administrative metadata only)
CREATE OR REPLACE VIEW v_it_admin_accounts AS
  SELECT user_id, role, status, is_verified, is_away, created_at FROM users;

CREATE OR REPLACE VIEW v_it_admin_events AS
  SELECT log_id, user_id, module, action, ip_address, description, created_at
  FROM audit_log WHERE module IN ('SECURITY','SYSTEM');

CREATE OR REPLACE VIEW v_it_admin_table_stats AS
  SELECT table_name AS table_name, table_rows AS approx_rows,
         data_length AS data_bytes, index_length AS index_bytes, update_time AS last_update
  FROM information_schema.tables WHERE table_schema = 'parish_is';

-- Database accounts and their rights are in 03_app_user.sql (optional on a laptop, recommended on a server).
