# Patches

Upgrade scripts for a database that was created **before** `01_schema.sql` existed. A new database does not need them: `01_schema.sql` already contains all of these changes.

Run them in order, once each, as the MySQL admin user: `001`, `002`, `006`, `007`, `008`. Running one twice fails because the table or column already exists; that is harmless.

When you change an entity class, add the column to `01_schema.sql` and put an `ALTER TABLE` script here for databases that already exist.
