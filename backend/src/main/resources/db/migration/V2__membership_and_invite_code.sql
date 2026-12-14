ALTER TABLE daret_group
    ADD COLUMN invite_code VARCHAR(8);

UPDATE daret_group
SET invite_code = upper(substr(md5(random()::text || id::text), 1, 8))
WHERE invite_code IS NULL;

ALTER TABLE daret_group
    ALTER COLUMN invite_code SET NOT NULL;

ALTER TABLE daret_group
    ADD CONSTRAINT uq_daret_group_invite_code UNIQUE (invite_code);

UPDATE membership
SET role = 'ORGANIZER'
WHERE role = 'ADMIN';
