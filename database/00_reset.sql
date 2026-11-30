-- DELETES the whole parish_is database: every table, every row.
-- Use it to start the demo again from nothing:  00_reset.sql, then 01_schema.sql, then 02_seed_demo.sql.
-- Also empty the uploads folder, because the files there belong to the rows that are being deleted.
-- Never run this on a database that holds real parish records.
DROP DATABASE IF EXISTS parish_is;
