-- The demo check-in account must be explicitly scoped to cinemas. Role checks
-- decide what an account may do; cinema_admin decides where it may do it.
INSERT INTO cinema_admin (user_id, cinema_id)
SELECT u.id, c.id
FROM app_user u
JOIN cinema c ON c.id IN (1, 2, 3)
WHERE u.phone = '13800000003'
  AND NOT EXISTS (
      SELECT 1 FROM cinema_admin ca
      WHERE ca.user_id = u.id AND ca.cinema_id = c.id
  );
