CREATE TABLE app_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    phone VARCHAR(20) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    nickname VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE role (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    code VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(60) NOT NULL
);

CREATE TABLE user_role (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES role(id)
);

CREATE TABLE movie (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    title VARCHAR(120) NOT NULL,
    original_title VARCHAR(160),
    poster_url VARCHAR(500),
    backdrop_url VARCHAR(500),
    synopsis TEXT,
    duration_minutes INT NOT NULL,
    release_date DATE,
    rating DECIMAL(3,1),
    status VARCHAR(20) NOT NULL DEFAULT 'SHOWING',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_movie_status (status)
);

CREATE TABLE cinema (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    city_code VARCHAR(20) NOT NULL,
    name VARCHAR(120) NOT NULL,
    address VARCHAR(255) NOT NULL,
    longitude DECIMAL(10,7),
    latitude DECIMAL(10,7),
    phone VARCHAR(30),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_cinema_city (city_code, status)
);

CREATE TABLE cinema_admin (
    user_id BIGINT NOT NULL,
    cinema_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, cinema_id),
    CONSTRAINT fk_cinema_admin_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    CONSTRAINT fk_cinema_admin_cinema FOREIGN KEY (cinema_id) REFERENCES cinema(id)
);

CREATE TABLE hall (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    cinema_id BIGINT NOT NULL,
    name VARCHAR(60) NOT NULL,
    seat_rows INT NOT NULL,
    seat_columns INT NOT NULL,
    screen_type VARCHAR(20) NOT NULL DEFAULT 'STANDARD',
    CONSTRAINT fk_hall_cinema FOREIGN KEY (cinema_id) REFERENCES cinema(id)
);

CREATE TABLE hall_seat (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    hall_id BIGINT NOT NULL,
    row_no INT NOT NULL,
    column_no INT NOT NULL,
    seat_label VARCHAR(12) NOT NULL,
    seat_type VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_hall_seat_hall FOREIGN KEY (hall_id) REFERENCES hall(id),
    UNIQUE KEY uk_hall_seat_position (hall_id, row_no, column_no)
);

CREATE TABLE screening (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    movie_id BIGINT NOT NULL,
    cinema_id BIGINT NOT NULL,
    hall_id BIGINT NOT NULL,
    starts_at TIMESTAMP NOT NULL,
    ends_at TIMESTAMP NOT NULL,
    language VARCHAR(30) NOT NULL DEFAULT '国语',
    format VARCHAR(20) NOT NULL DEFAULT '2D',
    base_price INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ON_SALE',
    CONSTRAINT fk_screening_movie FOREIGN KEY (movie_id) REFERENCES movie(id),
    CONSTRAINT fk_screening_cinema FOREIGN KEY (cinema_id) REFERENCES cinema(id),
    CONSTRAINT fk_screening_hall FOREIGN KEY (hall_id) REFERENCES hall(id),
    INDEX idx_screening_cinema_time (cinema_id, starts_at),
    INDEX idx_screening_movie_time (movie_id, starts_at)
);

CREATE TABLE screening_seat (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    screening_id BIGINT NOT NULL,
    hall_seat_id BIGINT NOT NULL,
    row_no INT NOT NULL,
    column_no INT NOT NULL,
    seat_label VARCHAR(12) NOT NULL,
    price INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    hold_token VARCHAR(80),
    hold_expires_at TIMESTAMP NULL,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT fk_screening_seat_screening FOREIGN KEY (screening_id) REFERENCES screening(id),
    CONSTRAINT fk_screening_seat_template FOREIGN KEY (hall_seat_id) REFERENCES hall_seat(id),
    UNIQUE KEY uk_screening_seat (screening_id, hall_seat_id),
    INDEX idx_screening_seat_status (screening_id, status)
);

CREATE TABLE seat_hold (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    hold_token VARCHAR(80) NOT NULL,
    user_id BIGINT NOT NULL,
    screening_id BIGINT NOT NULL,
    screening_seat_id BIGINT NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    consumed BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_hold_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    CONSTRAINT fk_hold_screening FOREIGN KEY (screening_id) REFERENCES screening(id),
    CONSTRAINT fk_hold_seat FOREIGN KEY (screening_seat_id) REFERENCES screening_seat(id),
    INDEX idx_hold_token (hold_token)
);

CREATE TABLE ticket_order (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_no VARCHAR(40) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    screening_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    total_amount INT NOT NULL,
    contact_name VARCHAR(60) NOT NULL,
    contact_phone VARCHAR(20) NOT NULL,
    idempotency_key VARCHAR(80) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    paid_at TIMESTAMP NULL,
    closed_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_order_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    CONSTRAINT fk_order_screening FOREIGN KEY (screening_id) REFERENCES screening(id),
    UNIQUE KEY uk_order_idempotency (user_id, idempotency_key),
    INDEX idx_order_user_created (user_id, created_at)
);

CREATE TABLE order_item (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    screening_seat_id BIGINT NOT NULL,
    seat_label VARCHAR(12) NOT NULL,
    unit_price INT NOT NULL,
    CONSTRAINT fk_order_item_order FOREIGN KEY (order_id) REFERENCES ticket_order(id),
    CONSTRAINT fk_order_item_seat FOREIGN KEY (screening_seat_id) REFERENCES screening_seat(id),
    UNIQUE KEY uk_order_item_seat (order_id, screening_seat_id)
);

CREATE TABLE payment (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    provider VARCHAR(30) NOT NULL,
    provider_trade_no VARCHAR(80) NOT NULL UNIQUE,
    amount INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    paid_at TIMESTAMP NULL,
    CONSTRAINT fk_payment_order FOREIGN KEY (order_id) REFERENCES ticket_order(id)
);

CREATE TABLE ticket (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_item_id BIGINT NOT NULL UNIQUE,
    screening_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    ticket_no VARCHAR(40) NOT NULL UNIQUE,
    pickup_code VARCHAR(16) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL DEFAULT 'ISSUED',
    issued_at TIMESTAMP NOT NULL,
    used_at TIMESTAMP NULL,
    CONSTRAINT fk_ticket_order_item FOREIGN KEY (order_item_id) REFERENCES order_item(id),
    CONSTRAINT fk_ticket_screening FOREIGN KEY (screening_id) REFERENCES screening(id),
    CONSTRAINT fk_ticket_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    INDEX idx_ticket_user (user_id, status)
);

CREATE TABLE checkin (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    ticket_id BIGINT NOT NULL,
    operator_id BIGINT NOT NULL,
    cinema_id BIGINT NOT NULL,
    checked_at TIMESTAMP NOT NULL,
    result VARCHAR(20) NOT NULL,
    CONSTRAINT fk_checkin_ticket FOREIGN KEY (ticket_id) REFERENCES ticket(id),
    CONSTRAINT fk_checkin_operator FOREIGN KEY (operator_id) REFERENCES app_user(id),
    CONSTRAINT fk_checkin_cinema FOREIGN KEY (cinema_id) REFERENCES cinema(id)
);

