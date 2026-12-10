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

CREATE UNIQUE INDEX IF NOT EXISTS uk_payments_one_success_per_order
    ON payments (order_id)
    WHERE status = 'SUCCESS';
