-- Completing a job. A checkout keeps the Homa values in force when it started, and now that includes the length of the
-- Protection Window and when providers are reminded to complete the job (P3, HANDLE-4). Checkouts that already exist
-- were made under 24 hours and a reminder at the job end and 2 hours later, so that is what they keep.
ALTER TABLE checkout
    ADD COLUMN protection_extension_minutes bigint NOT NULL DEFAULT 1440,
    ADD COLUMN completion_reminder_minutes  jsonb  NOT NULL DEFAULT '[0, 120]';
ALTER TABLE checkout
    ALTER COLUMN protection_extension_minutes DROP DEFAULT,
    ALTER COLUMN completion_reminder_minutes DROP DEFAULT;

-- A reservation can be Completed, with the keys of its after-photos, and counts the reminders it has sent (HANDLE-3,
-- HANDLE-4).
ALTER TABLE reservation DROP CONSTRAINT reservation_status_check;
ALTER TABLE reservation
    ADD CONSTRAINT reservation_status_check
        CHECK (status IN ('REQUESTED', 'RESERVED', 'COMPLETED', 'WITHDRAWN', 'DECLINED', 'EXPIRED')),
    ADD COLUMN after_photos    jsonb NOT NULL DEFAULT '[]',
    ADD COLUMN reminders_sent  int   NOT NULL DEFAULT 0;

-- Finds the jobs that ended and were not marked Completed, to remind their providers (HANDLE-4).
CREATE INDEX reservation_awaiting_completion ON reservation (id) WHERE status = 'RESERVED';
