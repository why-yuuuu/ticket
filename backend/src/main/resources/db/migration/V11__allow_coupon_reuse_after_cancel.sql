-- A claim may be attached to several historical orders after cancelled orders
-- release it. CouponClaim.status LOCKED is the authoritative single-use guard.
ALTER TABLE ticket_order DROP FOREIGN KEY fk_order_coupon_claim;
ALTER TABLE ticket_order ADD INDEX idx_order_coupon_claim (coupon_claim_id);
ALTER TABLE ticket_order DROP INDEX uk_order_coupon_claim;
ALTER TABLE ticket_order
    ADD CONSTRAINT fk_order_coupon_claim
        FOREIGN KEY (coupon_claim_id) REFERENCES coupon_claim(id);
