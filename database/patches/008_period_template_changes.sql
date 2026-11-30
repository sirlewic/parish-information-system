USE parish_is;
-- Counts how many times the template of a period was swapped (the app allows 3).
ALTER TABLE issuance_periods
  ADD COLUMN template_changes INT NOT NULL DEFAULT 0;
