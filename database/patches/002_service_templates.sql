-- Run once against parish_is (MySQL on port 3307) BEFORE starting the new version of the app.
-- A template remembers the SHAPE of a service (kind, time, title, and the labels of its reading and song slots).
-- It never stores passages, song titles, dates, or collects: those change every time.
USE parish_is;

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
