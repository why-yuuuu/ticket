INSERT INTO role (code, name) VALUES
    ('USER', '观众'),
    ('CINEMA_ADMIN', '影院运营'),
    ('CHECKIN_STAFF', '检票员'),
    ('PLATFORM_ADMIN', '平台管理员');

-- Demo-only accounts for the local dataset. The password hash below is generated
-- from a local demo credential and must never be reused outside development.
INSERT INTO app_user (phone, password_hash, nickname, status) VALUES
    ('13800000001', '$2a$10$aPbVpbFtxyHZYPP1sMtseuvJXWP76zYK63OFsWWX52bjCyI.zRYc2', '观众小幕', 'ACTIVE'),
    ('13800000002', '$2a$10$aPbVpbFtxyHZYPP1sMtseuvJXWP76zYK63OFsWWX52bjCyI.zRYc2', '影院运营', 'ACTIVE'),
    ('13800000003', '$2a$10$aPbVpbFtxyHZYPP1sMtseuvJXWP76zYK63OFsWWX52bjCyI.zRYc2', '检票员', 'ACTIVE'),
    ('13800000004', '$2a$10$aPbVpbFtxyHZYPP1sMtseuvJXWP76zYK63OFsWWX52bjCyI.zRYc2', '平台管理员', 'ACTIVE');

INSERT INTO user_role (user_id, role_id)
SELECT u.id, r.id FROM app_user u JOIN role r ON r.code = 'USER' WHERE u.phone = '13800000001'
UNION ALL
SELECT u.id, r.id FROM app_user u JOIN role r ON r.code = 'CINEMA_ADMIN' WHERE u.phone = '13800000002'
UNION ALL
SELECT u.id, r.id FROM app_user u JOIN role r ON r.code = 'CHECKIN_STAFF' WHERE u.phone = '13800000003'
UNION ALL
SELECT u.id, r.id FROM app_user u JOIN role r ON r.code = 'PLATFORM_ADMIN' WHERE u.phone = '13800000004';

INSERT INTO movie (title, original_title, poster_url, synopsis, duration_minutes, release_date, rating, status) VALUES
    ('沙丘：第二部', 'Dune: Part Two', '/assets/posters/dune-two.jpg', '保罗与弗雷曼人结盟，踏上复仇与预言交织的旅程。', 166, '2024-03-08', 8.9, 'SHOWING'),
    ('奥本海默', 'Oppenheimer', '/assets/posters/oppenheimer.jpg', '原子弹之父在科学、权力与良知之间的抉择。', 180, '2023-08-30', 8.8, 'SHOWING'),
    ('蜘蛛侠：纵横宇宙', 'Spider-Man: Across the Spider-Verse', '/assets/posters/spider-verse.jpg', '迈尔斯穿越多元宇宙，重新定义英雄与命运。', 140, '2023-06-02', 8.7, 'SHOWING'),
    ('流浪地球2', 'The Wandering Earth II', '/assets/posters/wandering-earth-2.jpg', '太阳危机逼近，人类以行星发动机寻找新的家园。', 173, '2023-01-22', 8.3, 'SHOWING'),
    ('周处除三害', 'The Pig, the Snake and the Pigeon', '/assets/posters/pig-snake-pigeon.jpg', '通缉犯在生命尽头试图留下自己的名字。', 134, '2024-03-01', 8.1, 'SHOWING'),
    ('沙丘', 'Dune', '/assets/posters/dune.jpg', '少年保罗踏入厄拉科斯，卷入家族与帝国的争斗。', 155, '2021-10-22', 8.0, 'SHOWING');

INSERT INTO cinema (city_code, name, address, longitude, latitude, phone, status) VALUES
    ('310000', '幕间影城 · 静安店', '上海市静安区南京西路 1266 号', 121.4592000, 31.2295000, '021-60000001', 'ACTIVE'),
    ('310000', '幕间影城 · 徐汇店', '上海市徐汇区虹桥路 1 号', 121.4375000, 31.1951000, '021-60000002', 'ACTIVE'),
    ('310000', '幕间影城 · 陆家嘴店', '上海市浦东新区陆家嘴环路 1000 号', 121.5051000, 31.2397000, '021-60000003', 'ACTIVE'),
    ('310000', '幕间影城 · 五角场店', '上海市杨浦区淞沪路 77 号', 121.5140000, 31.3000000, '021-60000004', 'ACTIVE'),
    ('310000', '幕间影城 · 中山公园店', '上海市长宁区长宁路 1018 号', 121.4173000, 31.2193000, '021-60000005', 'ACTIVE'),
    ('310000', '幕间影城 · 大宁店', '上海市静安区共和新路 1878 号', 121.4488000, 31.2855000, '021-60000006', 'ACTIVE'),
    ('310000', '幕间影城 · 前滩店', '上海市浦东新区东育路 500 号', 121.4769000, 31.1499000, '021-60000007', 'ACTIVE'),
    ('310000', '幕间影城 · 虹桥店', '上海市闵行区申长路 688 号', 121.3190000, 31.1930000, '021-60000008', 'ACTIVE');

INSERT INTO cinema_admin (user_id, cinema_id)
SELECT u.id, c.id FROM app_user u JOIN cinema c ON c.id IN (1, 2, 3)
WHERE u.phone = '13800000002';

INSERT INTO hall (cinema_id, name, seat_rows, seat_columns, screen_type)
SELECT id, '1 号厅', 8, 12, 'STANDARD' FROM cinema
UNION ALL
SELECT id, '2 号厅', 8, 12, 'STANDARD' FROM cinema
UNION ALL
SELECT id, 'IMAX 厅', 9, 14, 'IMAX' FROM cinema;

INSERT INTO hall_seat (hall_id, row_no, column_no, seat_label, seat_type, enabled)
SELECT h.id, r.n, c.n, CONCAT(CHAR(64 + r.n), c.n), 'NORMAL', TRUE
FROM hall h
JOIN (SELECT 1 n UNION SELECT 2 UNION SELECT 3 UNION SELECT 4
      UNION SELECT 5 UNION SELECT 6 UNION SELECT 7 UNION SELECT 8 UNION SELECT 9) r
JOIN (SELECT 1 n UNION SELECT 2 UNION SELECT 3 UNION SELECT 4 UNION SELECT 5 UNION SELECT 6
      UNION SELECT 7 UNION SELECT 8 UNION SELECT 9 UNION SELECT 10 UNION SELECT 11
      UNION SELECT 12 UNION SELECT 13 UNION SELECT 14) c
WHERE r.n <= h.seat_rows AND c.n <= h.seat_columns;

-- Three screenings per cinema, spread over the next three days.
INSERT INTO screening (movie_id, cinema_id, hall_id, starts_at, ends_at, language, format, base_price, status)
SELECT
    ((c.id + d.n - 2) % 6) + 1,
    c.id,
    h.id,
    TIMESTAMPADD(DAY, d.n - 1, TIMESTAMP(CURRENT_DATE, '10:30:00')),
    TIMESTAMPADD(MINUTE, 150, TIMESTAMPADD(DAY, d.n - 1, TIMESTAMP(CURRENT_DATE, '10:30:00'))),
    '国语',
    IF(h.screen_type = 'IMAX', 'IMAX', '2D'),
    IF(h.screen_type = 'IMAX', 7600, 4600),
    'ON_SALE'
FROM cinema c
JOIN hall h ON h.cinema_id = c.id AND h.name = '1 号厅'
JOIN (SELECT 1 n UNION SELECT 2 UNION SELECT 3) d;

INSERT INTO screening (movie_id, cinema_id, hall_id, starts_at, ends_at, language, format, base_price, status)
SELECT
    ((c.id + 2) % 6) + 1,
    c.id,
    h.id,
    TIMESTAMPADD(DAY, 1, TIMESTAMP(CURRENT_DATE, '15:00:00')),
    TIMESTAMPADD(MINUTE, 150, TIMESTAMPADD(DAY, 1, TIMESTAMP(CURRENT_DATE, '15:00:00'))),
    '英语',
    'IMAX',
    7600,
    'ON_SALE'
FROM cinema c
JOIN hall h ON h.cinema_id = c.id AND h.name = 'IMAX 厅';

INSERT INTO screening_seat (screening_id, hall_seat_id, row_no, column_no, seat_label, price, status)
SELECT s.id, hs.id, hs.row_no, hs.column_no, hs.seat_label,
       s.base_price + IF(hs.row_no <= 2, 600, 0),
       'AVAILABLE'
FROM screening s
JOIN hall_seat hs ON hs.hall_id = s.hall_id;

