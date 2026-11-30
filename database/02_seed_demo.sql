-- Parish IS demo data. Run AFTER 01_schema.sql, on an empty database.
--
-- All people are made up. All eight accounts share one development password (the same one the old test accounts used).
-- Change the password or delete these accounts before the system holds real data.
-- Dates are worked out from today, so the demo always looks current: services this week, an open issuance period, collections for recent Sundays.
--
-- Copy the folder database/demo-uploads/ into the uploads folder (see README.md): the certificate template and
-- document rows below point at those files.
USE parish_is;

-- ---------------------------------------------------------------- accounts
INSERT INTO users (full_name, email, phone, password_hash, role, is_verified, is_away, status) VALUES
 ('Rev. Peter Mwangi', 'vicar@test.parish', NULL, '$2b$12$C/6v3uzFypFXR8WncTKa6uoUCETiwcjWnklYRCiZjbsGgwZY/Vcpq', 'VICAR', 1, 0, 'ACTIVE'),
 ('Rev. Grace Achieng', 'curate@test.parish', NULL, '$2b$12$C/6v3uzFypFXR8WncTKa6uoUCETiwcjWnklYRCiZjbsGgwZY/Vcpq', 'CURATE', 1, 0, 'ACTIVE'),
 ('Mary Wanjiru', 'secretary@test.parish', NULL, '$2b$12$C/6v3uzFypFXR8WncTKa6uoUCETiwcjWnklYRCiZjbsGgwZY/Vcpq', 'SECRETARY', 1, 0, 'ACTIVE'),
 ('Brian Otieno', 'itadmin@test.parish', NULL, '$2b$12$C/6v3uzFypFXR8WncTKa6uoUCETiwcjWnklYRCiZjbsGgwZY/Vcpq', 'IT_ADMIN', 1, 0, 'ACTIVE'),
 ('Kevin Mutua', 'media@test.parish', NULL, '$2b$12$C/6v3uzFypFXR8WncTKa6uoUCETiwcjWnklYRCiZjbsGgwZY/Vcpq', 'MEDIA_TEAM', 1, 0, 'ACTIVE'),
 ('Esther Njeri', 'praise@test.parish', NULL, '$2b$12$C/6v3uzFypFXR8WncTKa6uoUCETiwcjWnklYRCiZjbsGgwZY/Vcpq', 'PRAISE_TEAM', 1, 0, 'ACTIVE'),
 ('John Kamau', 'member@test.parish', NULL, '$2b$12$C/6v3uzFypFXR8WncTKa6uoUCETiwcjWnklYRCiZjbsGgwZY/Vcpq', 'CONGREGANT', 1, 0, 'ACTIVE'),
 ('Linda Chebet', 'visitor@test.parish', NULL, '$2b$12$C/6v3uzFypFXR8WncTKa6uoUCETiwcjWnklYRCiZjbsGgwZY/Vcpq', 'CONGREGANT', 0, 0, 'ACTIVE');

SET @vicar := (SELECT user_id FROM users WHERE email = 'vicar@test.parish');
SET @curate := (SELECT user_id FROM users WHERE email = 'curate@test.parish');
SET @sec := (SELECT user_id FROM users WHERE email = 'secretary@test.parish');
SET @it := (SELECT user_id FROM users WHERE email = 'itadmin@test.parish');
SET @media := (SELECT user_id FROM users WHERE email = 'media@test.parish');
SET @praise := (SELECT user_id FROM users WHERE email = 'praise@test.parish');
SET @member := (SELECT user_id FROM users WHERE email = 'member@test.parish');
SET @visitor := (SELECT user_id FROM users WHERE email = 'visitor@test.parish');
SET @sun0 := DATE_SUB(CURDATE(), INTERVAL (DAYOFWEEK(CURDATE()) - 1) DAY);   -- the most recent Sunday (today if it is Sunday)

-- ---------------------------------------------------------------- services, readings, songs
INSERT INTO services (service_date, start_time, service_type, title, liturgical_name, collect_of_day, status, created_by) VALUES (DATE_ADD(@sun0, INTERVAL 7 DAY), '09:00:00', 'Sunday Service', 'Sunday Worship Service', NULL, NULL, 'PUBLISHED', @curate);
SET @s_next := LAST_INSERT_ID();
INSERT INTO services (service_date, start_time, service_type, title, liturgical_name, collect_of_day, status, created_by) VALUES (DATE_ADD(CURDATE(), INTERVAL 3 DAY), '18:30:00', 'Midweek Service', 'Midweek Prayer and Bible Study', NULL, NULL, 'PUBLISHED', @curate);
SET @s_mid := LAST_INSERT_ID();
INSERT INTO services (service_date, start_time, service_type, title, liturgical_name, collect_of_day, status, created_by) VALUES (@sun0, '09:00:00', 'Sunday Service', 'Sunday Worship Service', NULL, 'Almighty God, give us grace to hear your word with humble hearts and to live it each day. Through Jesus Christ our Lord. Amen.', 'PUBLISHED', @curate);
SET @s_cur := LAST_INSERT_ID();
INSERT INTO services (service_date, start_time, service_type, title, liturgical_name, collect_of_day, status, created_by) VALUES (DATE_SUB(@sun0, INTERVAL 7 DAY), '09:00:00', 'Holy Communion', 'Holy Communion', NULL, NULL, 'PUBLISHED', @vicar);
SET @s_p1 := LAST_INSERT_ID();
INSERT INTO services (service_date, start_time, service_type, title, liturgical_name, collect_of_day, status, created_by) VALUES (DATE_SUB(@sun0, INTERVAL 14 DAY), '09:00:00', 'Sunday Service', 'Sunday Worship Service', NULL, NULL, 'PUBLISHED', @curate);
SET @s_p2 := LAST_INSERT_ID();
INSERT INTO services (service_date, start_time, service_type, title, liturgical_name, collect_of_day, status, created_by) VALUES (DATE_SUB(@sun0, INTERVAL 21 DAY), '09:00:00', 'Sunday Service', 'Sunday Worship Service', NULL, NULL, 'PUBLISHED', @curate);
SET @s_p3 := LAST_INSERT_ID();
INSERT INTO services (service_date, start_time, service_type, title, liturgical_name, collect_of_day, status, created_by) VALUES (DATE_ADD(@sun0, INTERVAL 14 DAY), '09:00:00', 'Sunday Service', 'Sunday Worship Service (being planned)', NULL, NULL, 'DRAFT', @curate);
SET @s_draft := LAST_INSERT_ID();

INSERT INTO scripture_readings (service_id, reading_label, book_reference, sequence_no) VALUES
 (@s_next, 'First Reading', 'Isaiah 40:1-11', 1),
 (@s_next, 'Psalm', 'Psalm 23', 2),
 (@s_next, 'Gospel', 'John 10:11-18', 3),
 (@s_mid, 'First Reading', 'Proverbs 3:1-12', 1),
 (@s_cur, 'First Reading', 'Micah 6:6-8', 1),
 (@s_cur, 'Psalm', 'Psalm 15', 2),
 (@s_cur, 'Second Reading', 'James 2:14-26', 3),
 (@s_cur, 'Gospel', 'Matthew 25:31-46', 4),
 (@s_p1, 'First Reading', 'Exodus 16:2-15', 1),
 (@s_p1, 'Psalm', 'Psalm 78:23-29', 2),
 (@s_p1, 'Gospel', 'John 6:24-35', 3),
 (@s_p2, 'First Reading', 'Ruth 1:1-18', 1),
 (@s_p2, 'Psalm', 'Psalm 146', 2),
 (@s_p2, 'Gospel', 'Mark 12:28-34', 3),
 (@s_p3, 'First Reading', 'Joshua 24:1-15', 1),
 (@s_p3, 'Psalm', 'Psalm 34:15-22', 2),
 (@s_p3, 'Gospel', 'John 6:56-69', 3),
 (@s_draft, 'Gospel', 'Luke 18:9-14', 1);

INSERT INTO service_songs (service_id, song_title, hymn_number, service_slot, sequence_no, entered_by) VALUES
 (@s_next, 'Great is Thy Faithfulness', '25', 'Entrance', 1, @praise),
 (@s_next, 'The Lord is My Shepherd', NULL, 'Offertory', 2, @praise),
 (@s_next, 'Now Thank We All Our God', '12', 'Recessional', 3, @praise),
 (@s_cur, 'Come, Thou Fount of Every Blessing', '8', 'Entrance', 1, @praise),
 (@s_cur, 'Tazama Mungu', NULL, 'Before the Gospel', 2, @praise),
 (@s_cur, 'Amazing Grace', '1', 'Communion', 3, @praise),
 (@s_cur, 'Go Tell It on the Mountain', '40', 'Recessional', 4, @praise),
 (@s_p1, 'Holy, Holy, Holy', '3', 'Entrance', 1, @praise),
 (@s_p1, 'Bread of Heaven', '17', 'Communion', 2, @praise),
 (@s_p2, 'Blessed Assurance', '14', 'Entrance', 1, @praise),
 (@s_p2, 'How Great Thou Art', '2', 'Offertory', 2, @praise);

INSERT INTO sermons (service_id, sermon_title, preacher, notes, notes_added_by) VALUES
 (@s_cur, 'Faith that Does Something', 'Rev. Peter Mwangi', 'Text: James 2. Faith is shown by what we do. Three questions for the week: Who did I help? Who did I forgive? What did I give?', @curate);
SET @sm_cur := LAST_INSERT_ID();
INSERT INTO sermons (service_id, sermon_title, preacher, notes, notes_added_by) VALUES
 (@s_p1, 'Bread for the Journey', 'Rev. Grace Achieng', 'Text: John 6. Jesus feeds us in the Word and at the table. Come hungry.', @curate);
SET @sm_p1 := LAST_INSERT_ID();

INSERT INTO sermon_suggestions (sermon_id, user_id, suggestion_text, status, reviewed_by, submitted_at, reviewed_at) VALUES
 (@sm_p1, @member, 'Could the notes include the verse from Psalm 78 that was read? It helped me follow the sermon.', 'APPROVED', @vicar, DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY)),
 (@sm_cur, @member, 'A short list of the three weekly questions would be good to keep on the fridge.', 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 1 DAY), NULL);

-- ---------------------------------------------------------------- notices
INSERT INTO notices (title, body, visibility, start_date, end_date, posted_by) VALUES
 ('Harvest thanksgiving next month', 'Bring a gift of food for families in our outreach list. Baskets will be at the church door.', 'PUBLIC', DATE_SUB(CURDATE(), INTERVAL 3 DAY), DATE_ADD(CURDATE(), INTERVAL 25 DAY), @sec),
 ('Youth fellowship every Saturday', 'Saturdays at 3 pm in the parish hall. All teenagers are welcome.', 'PUBLIC', DATE_SUB(CURDATE(), INTERVAL 10 DAY), DATE_ADD(CURDATE(), INTERVAL 60 DAY), @media),
 ('Members: annual general meeting', 'The AGM is after the second service two Sundays from now. Reports will be shared beforehand.', 'MEMBERS_ONLY', DATE_SUB(CURDATE(), INTERVAL 2 DAY), DATE_ADD(CURDATE(), INTERVAL 14 DAY), @sec),
 ('Staff: sound system check', 'Media team, please test the microphones on Friday evening before Sunday services.', 'STAFF_ONLY', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_ADD(CURDATE(), INTERVAL 7 DAY), @curate),
 ('Church roof repair update', 'The repairs finished last month. Thank you to everyone who gave.', 'PUBLIC', DATE_SUB(CURDATE(), INTERVAL 60 DAY), DATE_SUB(CURDATE(), INTERVAL 20 DAY), @sec);

-- ---------------------------------------------------------------- sacramental records
INSERT INTO baptism_records (register_no, full_name, date_of_birth, baptism_date, father_name, mother_name, officiating_minister, recorded_by) VALUES ('REG-B-2026-001', 'Faith Wambui Njoroge', DATE_ADD(CURDATE(), INTERVAL -400 DAY), DATE_ADD(CURDATE(), INTERVAL -45 DAY), 'Samuel Njoroge', 'Ruth Njoroge', 'Rev. Peter Mwangi', @sec);
SET @b1 := LAST_INSERT_ID();
INSERT INTO sacrament_sponsors (baptism_id, full_name, role, sequence_no, eligibility_confirmed) VALUES (@b1, 'Daniel Kimani', 'GODPARENT', 1, 1);
INSERT INTO sacrament_sponsors (baptism_id, full_name, role, sequence_no, eligibility_confirmed) VALUES (@b1, 'Agnes Muthoni', 'GODPARENT', 2, 1);
INSERT INTO baptism_records (register_no, full_name, date_of_birth, baptism_date, father_name, mother_name, officiating_minister, recorded_by) VALUES ('REG-B-2026-002', 'Brian Kipchoge Rotich', DATE_ADD(CURDATE(), INTERVAL -1200 DAY), DATE_ADD(CURDATE(), INTERVAL -38 DAY), 'Joel Rotich', 'Naomi Rotich', 'Rev. Peter Mwangi', @sec);
SET @b2 := LAST_INSERT_ID();
INSERT INTO sacrament_sponsors (baptism_id, full_name, role, sequence_no, eligibility_confirmed) VALUES (@b2, 'Peter Cheruiyot', 'GODPARENT', 1, 1);
INSERT INTO sacrament_sponsors (baptism_id, full_name, role, sequence_no, eligibility_confirmed) VALUES (@b2, 'Sarah Jepkoech', 'GODPARENT', 2, 1);
INSERT INTO baptism_records (register_no, full_name, date_of_birth, baptism_date, father_name, mother_name, officiating_minister, recorded_by) VALUES ('REG-B-2026-003', 'Grace Akinyi Odhiambo', DATE_ADD(CURDATE(), INTERVAL -300 DAY), DATE_ADD(CURDATE(), INTERVAL -30 DAY), 'Paul Odhiambo', 'Lucy Odhiambo', 'Rev. Grace Achieng', @sec);
SET @b3 := LAST_INSERT_ID();
INSERT INTO sacrament_sponsors (baptism_id, full_name, role, sequence_no, eligibility_confirmed) VALUES (@b3, 'James Otieno', 'GODPARENT', 1, 1);
INSERT INTO sacrament_sponsors (baptism_id, full_name, role, sequence_no, eligibility_confirmed) VALUES (@b3, 'Mercy Atieno', 'GODPARENT', 2, 1);
INSERT INTO baptism_records (register_no, full_name, date_of_birth, baptism_date, father_name, mother_name, officiating_minister, recorded_by) VALUES ('REG-B-2026-004', 'Joseph Mutiso Kyalo', DATE_ADD(CURDATE(), INTERVAL -5000 DAY), DATE_ADD(CURDATE(), INTERVAL -21 DAY), NULL, NULL, 'Rev. Peter Mwangi', @sec);
SET @b4 := LAST_INSERT_ID();
INSERT INTO sacrament_sponsors (baptism_id, full_name, role, sequence_no, eligibility_confirmed) VALUES (@b4, 'David Mwende', 'ADULT_SPONSOR', 1, 1);
INSERT INTO baptism_records (register_no, full_name, date_of_birth, baptism_date, father_name, mother_name, officiating_minister, recorded_by) VALUES ('REG-B-2026-005', 'Naomi Wairimu Gathogo', DATE_ADD(CURDATE(), INTERVAL -250 DAY), DATE_ADD(CURDATE(), INTERVAL -14 DAY), 'Simon Gathogo', 'Jane Gathogo', 'Rev. Grace Achieng', @sec);
SET @b5 := LAST_INSERT_ID();
INSERT INTO sacrament_sponsors (baptism_id, full_name, role, sequence_no, eligibility_confirmed) VALUES (@b5, 'Anne Nyambura', 'GODPARENT', 1, 1);
INSERT INTO sacrament_sponsors (baptism_id, full_name, role, sequence_no, eligibility_confirmed) VALUES (@b5, 'Moses Karanja', 'GODPARENT', 2, 1);
INSERT INTO baptism_records (register_no, full_name, date_of_birth, baptism_date, father_name, mother_name, officiating_minister, recorded_by) VALUES ('REG-B-2026-006', 'Daniel Kiprop Langat', DATE_ADD(CURDATE(), INTERVAL -900 DAY), DATE_ADD(CURDATE(), INTERVAL -7 DAY), 'Isaac Langat', 'Hannah Langat', 'Rev. Peter Mwangi', @sec);
SET @b6 := LAST_INSERT_ID();
INSERT INTO sacrament_sponsors (baptism_id, full_name, role, sequence_no, eligibility_confirmed) VALUES (@b6, 'Caroline Chepkemoi', 'GODPARENT', 1, 1);
INSERT INTO sacrament_sponsors (baptism_id, full_name, role, sequence_no, eligibility_confirmed) VALUES (@b6, 'Elijah Koech', 'GODPARENT', 2, 1);

INSERT INTO confirmation_records (register_no, baptism_id, baptism_date, baptism_parish, full_name, date_of_birth, confirmation_date, officiating_bishop, recorded_by) VALUES ('REG-C-2026-001', @b1, DATE_ADD(CURDATE(), INTERVAL -2500 DAY), 'This parish', 'Esther Njeri Maina', DATE_ADD(CURDATE(), INTERVAL -4000 DAY), DATE_ADD(CURDATE(), INTERVAL -60 DAY), 'Rt. Rev. Joseph Kamau', @sec);
SET @c1 := LAST_INSERT_ID();
INSERT INTO confirmation_records (register_no, baptism_id, baptism_date, baptism_parish, full_name, date_of_birth, confirmation_date, officiating_bishop, recorded_by) VALUES ('REG-C-2026-002', NULL, DATE_ADD(CURDATE(), INTERVAL -2500 DAY), 'Holy Trinity Parish, Kisumu', 'Michael Ouma Otieno', DATE_ADD(CURDATE(), INTERVAL -5200 DAY), DATE_ADD(CURDATE(), INTERVAL -60 DAY), 'Rt. Rev. Joseph Kamau', @sec);
SET @c2 := LAST_INSERT_ID();
INSERT INTO confirmation_records (register_no, baptism_id, baptism_date, baptism_parish, full_name, date_of_birth, confirmation_date, officiating_bishop, recorded_by) VALUES ('REG-C-2026-003', NULL, DATE_ADD(CURDATE(), INTERVAL -2500 DAY), 'St. Andrew''s Parish, Nakuru', 'Ann Wanjiku Mburu', DATE_ADD(CURDATE(), INTERVAL -4600 DAY), DATE_ADD(CURDATE(), INTERVAL -60 DAY), 'Rt. Rev. Joseph Kamau', @sec);
SET @c3 := LAST_INSERT_ID();
INSERT INTO confirmation_records (register_no, baptism_id, baptism_date, baptism_parish, full_name, date_of_birth, confirmation_date, officiating_bishop, recorded_by) VALUES ('REG-C-2026-004', @b3, DATE_ADD(CURDATE(), INTERVAL -2500 DAY), 'This parish', 'Collins Kiptoo Sang', DATE_ADD(CURDATE(), INTERVAL -4200 DAY), DATE_ADD(CURDATE(), INTERVAL -60 DAY), 'Rt. Rev. Joseph Kamau', @sec);
SET @c4 := LAST_INSERT_ID();

-- ---------------------------------------------------------------- certificate templates and periods
INSERT INTO certificate_templates (template_name, certificate_type, version, status, file_path, original_name, file_type, file_size, sha256, uploaded_by, uploaded_at, approved_by, approved_at) VALUES ('Standard baptism certificate', 'BAPTISM', 'v1', 'RETIRED', 'templates/demo/baptism-certificate-v1-old.pdf', 'baptism-certificate-v1-old.pdf', 'PDF', 1881, '699b389e8d95377c108d91c073a80e747e895e7cf3a820af84eb8e7f0bd0c3bb', @sec, DATE_SUB(NOW(), INTERVAL 45 DAY), @vicar, DATE_SUB(NOW(), INTERVAL 40 DAY));
SET @tp_b1 := LAST_INSERT_ID();
INSERT INTO certificate_templates (template_name, certificate_type, version, status, file_path, original_name, file_type, file_size, sha256, uploaded_by, uploaded_at, approved_by, approved_at) VALUES ('Standard baptism certificate', 'BAPTISM', 'v2', 'APPROVED', 'templates/demo/baptism-certificate-v2.pdf', 'baptism-certificate-v2.pdf', 'PDF', 1917, '68e34c98cbfe1007cb2e2920f7f2ad294484c131e9c2a6c4f321dd9bbffcac86', @sec, DATE_SUB(NOW(), INTERVAL 45 DAY), @vicar, DATE_SUB(NOW(), INTERVAL 40 DAY));
SET @tp_b2 := LAST_INSERT_ID();
INSERT INTO certificate_templates (template_name, certificate_type, version, status, file_path, original_name, file_type, file_size, sha256, uploaded_by, uploaded_at, approved_by, approved_at) VALUES ('Standard baptism certificate', 'BAPTISM', 'v3', 'PENDING', 'templates/demo/baptism-certificate-v3-draft.pdf', 'baptism-certificate-v3-draft.pdf', 'PDF', 1886, 'cb2a2ca854b0392d08cea3bfc5611f82c6aa070ee60cc97e97a77f8610e55876', @sec, DATE_SUB(NOW(), INTERVAL 45 DAY), NULL, NULL);
SET @tp_b3 := LAST_INSERT_ID();
INSERT INTO certificate_templates (template_name, certificate_type, version, status, file_path, original_name, file_type, file_size, sha256, uploaded_by, uploaded_at, approved_by, approved_at) VALUES ('Standard confirmation certificate', 'CONFIRMATION', 'v1', 'APPROVED', 'templates/demo/confirmation-certificate-v1.pdf', 'confirmation-certificate-v1.pdf', 'PDF', 1916, 'edc9ce72f3cb0d14c978c076a2bc71b2e6fee8e56af1824453a4ce19cc74b69e', @sec, DATE_SUB(NOW(), INTERVAL 45 DAY), @vicar, DATE_SUB(NOW(), INTERVAL 40 DAY));
SET @tp_c1 := LAST_INSERT_ID();

INSERT INTO issuance_periods (period_name, certificate_type, template_id, start_date, end_date, opened_by) VALUES
 ('Baptism certificates, earlier this year', 'BAPTISM', @tp_b1, DATE_SUB(CURDATE(), INTERVAL 210 DAY), DATE_SUB(CURDATE(), INTERVAL 61 DAY), @vicar);
INSERT INTO issuance_periods (period_name, certificate_type, template_id, start_date, end_date, opened_by) VALUES
 ('Baptism certificates, current', 'BAPTISM', @tp_b2, DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 90 DAY), @vicar);
SET @pd_b := LAST_INSERT_ID();
INSERT INTO issuance_periods (period_name, certificate_type, template_id, start_date, end_date, opened_by) VALUES
 ('Confirmation certificates, current', 'CONFIRMATION', @tp_c1, DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 90 DAY), @vicar);
SET @pd_c := LAST_INSERT_ID();

-- ---------------------------------------------------------------- certificates in every stage
-- Baptism 1: ISSUED (authorised, printed, signed copy uploaded)
INSERT INTO certificates (certificate_no, certificate_type, period_id, baptism_id, status, authorised_by, authorised_at, printed_by, printed_at, print_count, issued_at)
 VALUES (CONCAT('BAP-', YEAR(CURDATE()), '-0001'), 'BAPTISM', @pd_b, @b1, 'ISSUED', @vicar, DATE_SUB(NOW(), INTERVAL 20 DAY), @sec, DATE_SUB(NOW(), INTERVAL 19 DAY), 1, DATE_SUB(NOW(), INTERVAL 18 DAY));
SET @ct_issued := LAST_INSERT_ID();
-- Baptism 2: AUTHORISED (the Secretary can print it)
INSERT INTO certificates (certificate_no, certificate_type, period_id, baptism_id, status, authorised_by, authorised_at, print_count)
 VALUES (CONCAT('BAP-', YEAR(CURDATE()), '-0002'), 'BAPTISM', @pd_b, @b2, 'AUTHORISED', @vicar, DATE_SUB(NOW(), INTERVAL 1 DAY), 0);
-- Baptism 3: PENDING (waiting for the Vicar)
INSERT INTO certificates (certificate_no, certificate_type, period_id, baptism_id, status, print_count)
 VALUES (CONCAT('BAP-', YEAR(CURDATE()), '-0003'), 'BAPTISM', @pd_b, @b3, 'PENDING', 0);
-- Confirmation 1: PRINTED (waiting for the signed copy to be uploaded)
INSERT INTO certificates (certificate_no, certificate_type, period_id, confirmation_id, status, authorised_by, authorised_at, printed_by, printed_at, print_count)
 VALUES (CONCAT('CON-', YEAR(CURDATE()), '-0001'), 'CONFIRMATION', @pd_c, @c1, 'PRINTED', @vicar, DATE_SUB(NOW(), INTERVAL 3 DAY), @sec, DATE_SUB(NOW(), INTERVAL 2 DAY), 1);

INSERT INTO certificate_documents (certificate_id, doc_type, description, file_path, original_name, file_type, file_size, sha256, version_no, uploaded_by, uploaded_at) VALUES
 (@ct_issued, 'FINAL_COPY', 'Signed copy, scanned', 'certificates/demo/signed-copy-baptism-1.pdf', 'signed-copy-baptism-1.pdf', 'PDF', 1855, '407f69bc5f0a0ea641b07a6e02aab87dc0b2779a451063160015e1d2da9f83b1', 1, @sec, DATE_SUB(NOW(), INTERVAL 18 DAY)),
 (@ct_issued, 'SUPPORTING', 'Baptism register page', 'certificates/demo/register-page-baptism-1.pdf', 'register-page-baptism-1.pdf', 'PDF', 1864, 'f784c08b40156fb0f184e9956593b47777351ba502b1941d7ccfca95a2dc337b', 1, @sec, DATE_SUB(NOW(), INTERVAL 19 DAY));

-- ---------------------------------------------------------------- finance (church totals only)
INSERT INTO weekly_collections (week_start_date, total_amount, notes, recorded_by) VALUES
 (DATE_SUB(@sun0, INTERVAL 63 DAY), 48250.00, 'Includes special offering', @sec),
 (DATE_SUB(@sun0, INTERVAL 56 DAY), 52100.00, 'Offertory and tithes', @sec),
 (DATE_SUB(@sun0, INTERVAL 49 DAY), 45800.00, 'Offertory and tithes', @sec),
 (DATE_SUB(@sun0, INTERVAL 42 DAY), 61300.00, 'Includes special offering', @sec),
 (DATE_SUB(@sun0, INTERVAL 35 DAY), 49950.00, 'Offertory and tithes', @sec),
 (DATE_SUB(@sun0, INTERVAL 28 DAY), 53400.00, 'Offertory and tithes', @sec),
 (DATE_SUB(@sun0, INTERVAL 21 DAY), 47600.00, 'Includes special offering', @sec),
 (DATE_SUB(@sun0, INTERVAL 14 DAY), 56200.00, 'Offertory and tithes', @sec),
 (DATE_SUB(@sun0, INTERVAL 7 DAY), 50800.00, 'Offertory and tithes', @sec),
 (DATE_SUB(@sun0, INTERVAL 0 DAY), 58900.00, 'Includes special offering', @sec);

INSERT INTO spending_records (category_id, spend_date, description, amount, payee, voucher_ref, recorded_by)
SELECT c.category_id, DATE_SUB(CURDATE(), INTERVAL x.d DAY), x.descr, x.amt, x.payee, x.v, @sec
FROM (
  SELECT 'Utilities' AS cat, 5 AS d, 'Electricity bill' AS descr, 8450.00 AS amt, 'Kenya Power' AS payee, 'V-0101' AS v
  UNION ALL SELECT 'Utilities', 12, 'Water bill', 3200.00, 'Nairobi Water', 'V-0102'
  UNION ALL SELECT 'Worship supplies', 9, 'Communion wine and wafers', 5600.00, 'Faith Church Supplies', 'V-0103'
  UNION ALL SELECT 'Maintenance and repairs', 20, 'Repair of hall door', 12500.00, 'Mwangi Hardware', 'V-0104'
  UNION ALL SELECT 'Mission and outreach', 15, 'Food parcels for 12 families', 18000.00, 'Outreach committee', 'V-0105'
  UNION ALL SELECT 'Administration', 3, 'Printing of service sheets', 4200.00, 'Quick Print', 'V-0106'
  UNION ALL SELECT 'Diocesan contributions', 30, 'Monthly diocesan contribution', 25000.00, 'ACK Diocese', 'V-0107'
) x JOIN expense_categories c ON c.category_name = x.cat;

-- ---------------------------------------------------------------- personal notes (private to John Kamau)
INSERT INTO personal_notes (user_id, service_id, note_text) VALUES
 (@member, @s_cur, 'Sermon on James 2: faith without action is dead. Ask the youth group to help with the food parcels.'),
 (@member, NULL, 'Prayer list: Mama Rose (recovering), the Kamaus, exam candidates.');

-- ---------------------------------------------------------------- a little activity history
INSERT INTO audit_log (user_id, affected_user_id, module, action, table_name, record_id, description, ip_address, created_at) VALUES
 (@sec, NULL, 'SACRAMENTS', 'CREATE', 'baptism_records', @b1, 'Baptism record REG-B-2026-001 created', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 44 DAY)),
 (@vicar, NULL, 'CERTIFICATES', 'APPROVE', 'certificate_templates', @tp_b2, 'Template Standard baptism certificate v2 approved', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 40 DAY)),
 (@vicar, NULL, 'CERTIFICATES', 'APPROVE', 'certificates', @ct_issued, 'Certificate authorised', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 20 DAY)),
 (@sec, NULL, 'CERTIFICATES', 'PRINT', 'certificates', @ct_issued, 'Certificate printed', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 19 DAY)),
 (@sec, NULL, 'CERTIFICATES', 'UPLOAD', 'certificates', @ct_issued, 'Signed copy uploaded', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 18 DAY)),
 (@sec, @member, 'ACCOUNTS', 'UPDATE', 'users', @member, 'Member verified', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 30 DAY));
