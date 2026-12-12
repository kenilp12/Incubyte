-- Normalize any legacy or unexpected role values safely before adding enum constraint
UPDATE users
SET role = UPPER(TRIM(role))
WHERE role IS NOT NULL
  AND role <> UPPER(TRIM(role));

UPDATE users
SET role = 'USER'
WHERE role IS NULL
   OR role NOT IN ('USER', 'ADMIN');

ALTER TABLE users
    ADD CONSTRAINT chk_users_role CHECK (role IN ('USER', 'ADMIN'));
