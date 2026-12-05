-- Slice 6: reports, suspension and the no-show record.

-- Provider: a provider Support suspended cannot be reserved until the suspension is lifted (REPORT-10).
ALTER TABLE provider
    ADD COLUMN suspended boolean NOT NULL DEFAULT false;

-- Reservation: a reservation can end by a confirmed no-show or by a suspension (REPORT-6 to REPORT-8, REPORT-11).
ALTER TABLE reservation DROP CONSTRAINT reservation_end_cause_check;
ALTER TABLE reservation
    ADD CONSTRAINT reservation_end_cause_check
        CHECK (end_cause IN ('CUSTOMER_CANCELLED', 'PROVIDER_CANCELLED', 'PROVIDER_NO_SHOW', 'CUSTOMER_NO_SHOW', 'SUSPENDED'));

-- Payment: the payout of a job that was Completed and then cancelled is never sent (REPORT-7), and the reports that are
-- open about a reservation hold its payout back, even before the payout exists (PAID-2).
ALTER TABLE payout DROP CONSTRAINT payout_status_check;
ALTER TABLE payout
    ADD CONSTRAINT payout_status_check
        CHECK (status IN ('WAITING', 'RELEASED', 'RETRYING', 'NEEDS_SUPPORT', 'CANCELLED'));

CREATE TABLE payment_open_report (
    report_id      text PRIMARY KEY,
    reservation_id text NOT NULL
);
CREATE INDEX payment_open_report_by_reservation ON payment_open_report (reservation_id);

-- Support: what it knows of each reservation, from Reservation's events (REPORT-1).
CREATE TABLE support_reservation (
    reservation_id       text        PRIMARY KEY,
    customer_id          text        NOT NULL,
    customer_account     text        NOT NULL,
    provider_id          text        NOT NULL,
    provider_account     text        NOT NULL,
    job_start            timestamptz NOT NULL,
    protection_window_end timestamptz NOT NULL,
    ended_before_start   boolean     NOT NULL
);
CREATE INDEX support_reservation_by_provider ON support_reservation (provider_id);

CREATE TABLE report (
    id             text             PRIMARY KEY,
    reservation_id text             NOT NULL,
    filer          text             NOT NULL CHECK (filer IN ('CUSTOMER', 'PROVIDER')),
    category       text             NOT NULL CHECK (category IN
                       ('PROVIDER_NO_SHOW', 'CUSTOMER_NO_SHOW', 'PROPERTY_DAMAGE', 'SAFETY_AND_MISCONDUCT', 'OTHER')),
    description    text             NOT NULL,
    photo          text,
    photo_latitude double precision,
    photo_longitude double precision,
    filed_at       timestamptz      NOT NULL,
    status         text             NOT NULL CHECK (status IN ('OPEN', 'RESOLVED')),
    resolution     text,
    resolved_at    timestamptz,
    version        bigint           NOT NULL
);
CREATE INDEX report_by_reservation ON report (reservation_id);

CREATE TABLE report_answer (
    report_id       text             NOT NULL REFERENCES report (id) ON DELETE CASCADE,
    seq             int              NOT NULL,
    answered_by     text             NOT NULL CHECK (answered_by IN ('CUSTOMER', 'PROVIDER')),
    text            text             NOT NULL,
    photo           text,
    photo_latitude  double precision,
    photo_longitude double precision,
    answered_at     timestamptz      NOT NULL,
    PRIMARY KEY (report_id, seq)
);

-- A provider has at most one suspension that is not lifted (REPORT-10).
CREATE TABLE suspension (
    provider_id  text        NOT NULL,
    reason       text        NOT NULL,
    suspended_at timestamptz NOT NULL,
    lifted_at    timestamptz,
    PRIMARY KEY (provider_id, suspended_at)
);
CREATE UNIQUE INDEX suspension_one_active_per_provider ON suspension (provider_id) WHERE lifted_at IS NULL;

-- What Support sees of a provider before it suspends one: each reservation counts once for each kind (REPORT-10, HANDLE-2).
CREATE TABLE support_incident (
    kind           text        NOT NULL CHECK (kind IN ('CANCELLATION', 'NO_SHOW')),
    reservation_id text        NOT NULL,
    provider_id    text        NOT NULL,
    occurred_at    timestamptz NOT NULL,
    PRIMARY KEY (kind, reservation_id)
);
CREATE INDEX support_incident_by_provider ON support_incident (provider_id);
