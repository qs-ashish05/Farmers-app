BEGIN;

ALTER TABLE IF EXISTS customer_order
    DROP CONSTRAINT IF EXISTS customer_order_payment_status_check;

ALTER TABLE customer_order
    ADD CONSTRAINT customer_order_payment_status_check
    CHECK (payment_status IN ('PENDING_MANUAL', 'PENDING', 'PAID', 'FAILED', 'EXPIRED'));

COMMIT;