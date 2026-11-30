-- Older local databases may contain registered customers without the USER
-- membership because registration did not persist it.
INSERT IGNORE INTO user_role (user_id, role_id)
SELECT u.id, r.id
FROM app_user u
JOIN role r ON r.code = 'USER'
WHERE NOT EXISTS (
    SELECT 1 FROM user_role ur WHERE ur.user_id = u.id
);
