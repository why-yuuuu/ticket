CREATE TABLE coupon_template (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    cinema_id BIGINT NOT NULL,
    name VARCHAR(80) NOT NULL,
    discount_amount INT NOT NULL,
    min_spend INT NOT NULL DEFAULT 0,
    total_stock INT NOT NULL,
    remaining_stock INT NOT NULL,
    starts_at TIMESTAMP NOT NULL,
    ends_at TIMESTAMP NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_by BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_coupon_template_cinema FOREIGN KEY (cinema_id) REFERENCES cinema(id),
    CONSTRAINT fk_coupon_template_creator FOREIGN KEY (created_by) REFERENCES app_user(id),
    CONSTRAINT chk_coupon_template_amount CHECK (discount_amount > 0 AND min_spend >= 0),
    CONSTRAINT chk_coupon_template_stock CHECK (
        total_stock >= 0 AND remaining_stock >= 0 AND remaining_stock <= total_stock
    ),
    INDEX idx_coupon_template_cinema_time (cinema_id, status, starts_at, ends_at)
);

CREATE TABLE coupon_claim (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    coupon_template_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    claimed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    used_at TIMESTAMP NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_coupon_claim_template FOREIGN KEY (coupon_template_id) REFERENCES coupon_template(id),
    CONSTRAINT fk_coupon_claim_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    UNIQUE KEY uk_coupon_claim_user_template (user_id, coupon_template_id),
    INDEX idx_coupon_claim_user_status (user_id, status)
);

ALTER TABLE ticket_order
    ADD COLUMN original_amount INT NOT NULL DEFAULT 0 AFTER screening_id,
    ADD COLUMN discount_amount INT NOT NULL DEFAULT 0 AFTER original_amount,
    ADD COLUMN coupon_claim_id BIGINT NULL AFTER discount_amount;

UPDATE ticket_order SET original_amount = total_amount WHERE original_amount = 0;

ALTER TABLE ticket_order
    ADD CONSTRAINT fk_order_coupon_claim FOREIGN KEY (coupon_claim_id) REFERENCES coupon_claim(id),
    ADD UNIQUE KEY uk_order_coupon_claim (coupon_claim_id);

INSERT INTO coupon_template (
    cinema_id, name, discount_amount, min_spend, total_stock, remaining_stock,
    starts_at, ends_at, status, created_by
)
SELECT c.id, '初冬观影立减券', 1200, 5800, 120, 120,
       TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP),
       TIMESTAMPADD(DAY, 30, CURRENT_TIMESTAMP),
       'ACTIVE', u.id
FROM cinema c
JOIN app_user u ON u.phone = '13800000002'
WHERE c.id IN (1, 2, 3)
  AND NOT EXISTS (
      SELECT 1 FROM coupon_template ct
      WHERE ct.cinema_id = c.id AND ct.name = '初冬观影立减券'
  );

INSERT INTO coupon_template (
    cinema_id, name, discount_amount, min_spend, total_stock, remaining_stock,
    starts_at, ends_at, status, created_by
)
SELECT c.id, 'IMAX 专享立减券', 2000, 7600, 60, 60,
       TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP),
       TIMESTAMPADD(DAY, 14, CURRENT_TIMESTAMP),
       'ACTIVE', u.id
FROM cinema c
JOIN app_user u ON u.phone = '13800000002'
WHERE c.id IN (1, 2, 3)
  AND NOT EXISTS (
      SELECT 1 FROM coupon_template ct
      WHERE ct.cinema_id = c.id AND ct.name = 'IMAX 专享立减券'
  );
