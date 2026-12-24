-- Keep PostgreSQL-specific constraints that Hibernate cannot express, and
-- remove the previous CRUD model's method table (payment database was empty).
ALTER TABLE payments DROP CONSTRAINT IF EXISTS fkce1n8pa67lq4l57l9mhugdgab;
ALTER TABLE payments DROP COLUMN IF EXISTS payment_method_id;
ALTER TABLE payments DROP COLUMN IF EXISTS transaction_reference;
DROP TABLE IF EXISTS payment_methods;

ALTER TABLE payments DROP CONSTRAINT IF EXISTS payments_status_check;
ALTER TABLE payments
    ADD CONSTRAINT payments_status_check
    CHECK (status IN ('PENDING', 'SUCCESS', 'FAILED', 'REFUNDED'));

ALTER TABLE payments
    ADD COLUMN IF NOT EXISTS refunded_amount NUMERIC(12, 2) DEFAULT 0.00;
UPDATE payments SET refunded_amount = 0.00 WHERE refunded_amount IS NULL;
ALTER TABLE payments ALTER COLUMN refunded_amount SET NOT NULL;
ALTER TABLE payments ADD COLUMN IF NOT EXISTS refunded_at TIMESTAMP WITH TIME ZONE;

CREATE TABLE IF NOT EXISTS payment_processed_events (
    event_id VARCHAR(100) PRIMARY KEY,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_payments_one_success_per_order
    ON payments (order_id)
    WHERE status = 'SUCCESS';
