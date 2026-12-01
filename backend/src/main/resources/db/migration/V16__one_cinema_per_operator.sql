-- An operator account manages exactly one cinema. V15 already removed duplicate
-- cinema claims; this second unique key prevents one account from claiming more.
DELETE ca
  FROM cinema_admin ca
  JOIN cinema_admin keeper
    ON keeper.user_id = ca.user_id
   AND keeper.cinema_id < ca.cinema_id;

ALTER TABLE cinema_admin
    ADD UNIQUE KEY uk_cinema_admin_user (user_id);
