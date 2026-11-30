-- Keep the demo usable at any time of day. These evening slots are separate from
-- the baseline schedule in V2 so existing databases upgrade without duplicates.
INSERT INTO screening (
    movie_id, cinema_id, hall_id, starts_at, ends_at,
    language, format, base_price, status
)
SELECT
    ((c.id + d.n + s.n - 3) % 6) + 1,
    c.id,
    h.id,
    TIMESTAMPADD(MINUTE,
        CASE s.n
            WHEN 1 THEN 13 * 60
            WHEN 2 THEN 16 * 60 + 30
            WHEN 3 THEN 19 * 60
            ELSE 21 * 60 + 30
        END,
        TIMESTAMPADD(DAY, d.n, CURRENT_DATE)),
    TIMESTAMPADD(MINUTE, 150,
        TIMESTAMPADD(MINUTE,
            CASE s.n
                WHEN 1 THEN 13 * 60
                WHEN 2 THEN 16 * 60 + 30
                WHEN 3 THEN 19 * 60
                ELSE 21 * 60 + 30
            END,
            TIMESTAMPADD(DAY, d.n, CURRENT_DATE))),
    IF(s.n = 3, '英语', '国语'),
    IF(s.n = 4, 'IMAX', '2D'),
    IF(s.n = 4, 7600, 4600),
    'ON_SALE'
FROM cinema c
JOIN (SELECT 1 n UNION SELECT 2 UNION SELECT 3 UNION SELECT 4) d
JOIN (SELECT 1 n UNION SELECT 2 UNION SELECT 3 UNION SELECT 4) s
JOIN hall h ON h.cinema_id = c.id
    AND h.name = CASE WHEN MOD(c.id + s.n, 2) = 0 THEN '2 号厅' ELSE '1 号厅' END
WHERE MOD(c.id + s.n, 2) = CASE WHEN s.n IN (1, 2) THEN 0 ELSE 1 END;

INSERT INTO screening_seat (
    screening_id, hall_seat_id, row_no, column_no, seat_label, price, status
)
SELECT
    s.id,
    hs.id,
    hs.row_no,
    hs.column_no,
    hs.seat_label,
    s.base_price + IF(hs.row_no <= 2, 600, 0),
    'AVAILABLE'
FROM screening s
JOIN hall_seat hs ON hs.hall_id = s.hall_id
WHERE NOT EXISTS (
    SELECT 1 FROM screening_seat ss WHERE ss.screening_id = s.id
);
