-- One operator account owns exactly one cinema, and one cinema has one operator.
-- Historical demo data mapped several accounts to several cinemas. First keep
-- the lowest cinema per user, then keep the earliest account per cinema.
DELETE ca
  FROM cinema_admin ca
  JOIN cinema_admin keeper
    ON keeper.user_id = ca.user_id
   AND keeper.cinema_id < ca.cinema_id;

DELETE ca
  FROM cinema_admin ca
  JOIN cinema_admin keeper
    ON keeper.cinema_id = ca.cinema_id
   AND keeper.user_id < ca.user_id;

ALTER TABLE cinema_admin
    ADD UNIQUE KEY uk_cinema_admin_cinema (cinema_id);

ALTER TABLE ticket_order
    ADD COLUMN refunded_at TIMESTAMP NULL AFTER closed_at;
