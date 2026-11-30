-- Keep one customer role and one cinema operator role. Check-in is an operator
-- capability, not a separate product role.
INSERT IGNORE INTO user_role (user_id, role_id)
SELECT ur.user_id, operator_role.id
FROM user_role ur
JOIN role legacy_role ON legacy_role.id = ur.role_id
JOIN role operator_role ON operator_role.code = 'CINEMA_ADMIN'
WHERE legacy_role.code IN ('CHECKIN_STAFF', 'PLATFORM_ADMIN');

DELETE ur
FROM user_role ur
JOIN role r ON r.id = ur.role_id
WHERE r.code IN ('CHECKIN_STAFF', 'PLATFORM_ADMIN');

DELETE FROM role
WHERE code IN ('CHECKIN_STAFF', 'PLATFORM_ADMIN');

-- These hashes only protect local demo accounts whose password is published in
-- README and shown on the login screen. They are not used by registered users.
UPDATE app_user
SET password_hash = '$2a$10$9nBMSCAH6kGAk69MiH9V/e1vVm7BdDdQ5nvkkCXatQLYV8c0fmQD6'
WHERE phone IN ('13800000001', '13800000002', '13800000003', '13800000004');
