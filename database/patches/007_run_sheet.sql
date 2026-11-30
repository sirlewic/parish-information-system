USE parish_is;
ALTER TABLE services
  ADD COLUMN reopened_until     DATETIME NULL,
  ADD COLUMN run_sheet_taken_at DATETIME NULL,
  ADD COLUMN run_sheet_taken_by INT      NULL;