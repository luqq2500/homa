-- Cancelling a Reserved reservation. A checkout keeps the Homa values in force when it started, and now that includes how
-- long before the job start a customer can cancel for free (P3, CHANGE-4). Checkouts that already exist were made under
-- 24 hours, so that is what they keep.
ALTER TABLE checkout
    ADD COLUMN free_cancellation_minutes bigint NOT NULL DEFAULT 1440;
ALTER TABLE checkout
    ALTER COLUMN free_cancellation_minutes DROP DEFAULT;

-- A reservation can be Cancelled, and says who cancelled it: provider cancellations count toward suspension (HANDLE-2).
ALTER TABLE reservation DROP CONSTRAINT reservation_status_check;
ALTER TABLE reservation
    ADD CONSTRAINT reservation_status_check
        CHECK (status IN ('REQUESTED', 'RESERVED', 'COMPLETED', 'WITHDRAWN', 'DECLINED', 'EXPIRED', 'CANCELLED')),
    ADD COLUMN end_cause text CHECK (end_cause IN ('CUSTOMER_CANCELLED', 'PROVIDER_CANCELLED'));
