# Parish IS

A parish information system for an ACK parish: service orders, notices, sacramental records, certificates, finance summaries and private notes. Spring Boot 4, Thymeleaf, MySQL 8, Java 27.

## Set up (first time)

1. Create the database. In MySQL Workbench or the `mysql` client, run these in order:
   1. `database/01_schema.sql`
   2. `database/02_seed_demo.sql` (demo data; skip it for an empty system)
2. Copy the **contents** of `database/demo-uploads/` into the uploads folder (`./uploads` next to where the app runs, or the folder in `PARISH_UPLOAD_DIR` if you set it). You should end up with `uploads/templates/demo/...` and `uploads/certificates/demo/...`. The demo certificate templates and documents point at these files.
3. Set the environment variables (in IntelliJ: Run > Edit Configurations > Environment variables):

   | Variable | Meaning |
   |---|---|
   | `PARISH_DB_PASSWORD` | Your MySQL password. Required, no default. |
   | `PARISH_DB_USER`, `PARISH_DB_HOST`, `PARISH_DB_PORT` | Only if they differ from the defaults (`root`, `localhost`, `3306`). |

4. Run `ParishisApplication`, then open <http://localhost:8080>.

## Demo accounts

All eight share the development password you used for the old test accounts.

| Email | Role |
|---|---|
| vicar@test.parish | Vicar |
| curate@test.parish | Curate |
| secretary@test.parish | Secretary |
| itadmin@test.parish | IT Admin |
| media@test.parish | Media team |
| praise@test.parish | Praise team |
| member@test.parish | Verified congregant |
| visitor@test.parish | Congregant, not yet verified |

## The certificate demo

The seed leaves one certificate at every stage, so you can show the whole flow without waiting:

| Certificate | Stage | Who acts next |
|---|---|---|
| BAP-…-0003 | Pending | Vicar authorises |
| BAP-…-0002 | Authorised | Secretary prints |
| CON-…-0001 | Printed | Secretary uploads the signed copy and issues |
| BAP-…-0001 | Issued | Finished: shows the signed copy and supporting document |

Baptism records 4 to 6 and confirmation records 2 to 4 have **no** certificate yet, so you can create one live. There is an unapproved template (baptism v3) for the Vicar to approve, and a retired one.

## Two-step verification (MFA) demo

MFA is off by default so development is easy. To show it:

- `PARISH_MFA_ENFORCE=true`
- `PARISH_MFA_KEY` = a long random value (the key that encrypts authenticator secrets). Without it the app uses a development key and logs a warning.

Then the Vicar, Curate, Secretary and IT Admin are asked to set up an authenticator app at their next sign-in.

## Starting again

Run `database/00_reset.sql` (deletes the whole database), then `01` and `02` again, and empty the uploads folder before copying `demo-uploads` back in.

## Production

Start with `--spring.profiles.active=prod`. Use `database/03_app_user.sql` for a limited database account. Set `PARISH_MFA_ENFORCE=true` and a real `PARISH_MFA_KEY`. Delete the demo accounts.

## Tests

`mvn test`. The full-application test needs the database and runs only when `PARISH_DB_PASSWORD` is set; the others need nothing.

## Folders

- `backend/` the application (Maven project)
- `database/` schema, demo data, optional database user, upgrade patches
- `docs/` project report (kept out of Git)

## Live demo

The system is deployed on Railway and runs in a Docker container with a managed MySQL database and HTTPS.

**Live URL:** https://parish-information-system-production.up.railway.app/

Demo login details are provided to the examiners separately.
