-- Demo accounts are entered through the locally gated demo-login endpoint.
-- Replace the publicly known development hash with an unusable random hash.
UPDATE app_user
SET password_hash = '$2a$10$AOzS7fUpCFAdXMad9wwvruQ3oCY6Pxl4o1PBqZ4BtYYlx7c20GV2.'
WHERE phone IN ('13800000001', '13800000002', '13800000003', '13800000004');
