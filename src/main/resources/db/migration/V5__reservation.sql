-- The Reservation context. A checkout keeps the quote and the terms it was priced against (RES-9). It becomes a
-- reservation, with the same ID, once the payment is confirmed (RES-8). Each schedule and reservation carries a
-- version, so when two changes race the first one recorded wins (CHANGE-3, RES-12).

-- What Reservation knows of a customer, from the Customer context's events.
CREATE TABLE customer_profile (
    customer_id  text        PRIMARY KEY,
    account      text        NOT NULL UNIQUE,
    address      text        NOT NULL,
    city         text        NOT NULL,
    arrival_note text        NOT NULL,
    as_of        timestamptz NOT NULL
);

-- What Reservation knows of a provider's terms, from the Provider context's events.
CREATE TABLE provider_terms (
    provider_id              text        PRIMARY KEY,
    provider_account         text        NOT NULL,
    reservable               boolean     NOT NULL,
    jobs                     jsonb       NOT NULL,
    cities                   jsonb       NOT NULL,
    hourly_rate_sen          bigint      NOT NULL,
    travel_fee_sen           bigint      NOT NULL,
    acceptance_policy        text        NOT NULL CHECK (acceptance_policy IN ('INSTANT', 'REQUEST')),
    minimum_notice_minutes   bigint      NOT NULL,
    buffer_minutes           bigint      NOT NULL,
    minimum_helpers          int         NOT NULL,
    minimum_duration_minutes bigint      NOT NULL,
    active_helpers           int         NOT NULL,
    as_of                    timestamptz NOT NULL
);

-- One provider's time: working hours, busy time from the calendars, and the time each reservation holds (RES-10).
CREATE TABLE provider_schedule (
    provider_id          text        PRIMARY KEY,
    working_hours        jsonb       NOT NULL,
    working_hours_as_of  timestamptz NOT NULL,
    busy                 jsonb       NOT NULL,
    busy_as_of           timestamptz NOT NULL,
    held                 jsonb       NOT NULL,
    version              bigint      NOT NULL
);

-- One customer's held time (RES-11).
CREATE TABLE customer_schedule (
    customer_id text   PRIMARY KEY,
    held        jsonb  NOT NULL,
    version     bigint NOT NULL
);

CREATE TABLE checkout (
    id                        text        PRIMARY KEY,
    customer_id               text        NOT NULL,
    provider_id               text        NOT NULL,
    jobs                      jsonb       NOT NULL,
    job_start                 timestamptz NOT NULL,
    job_end                   timestamptz NOT NULL,
    address                   text        NOT NULL,
    city                      text        NOT NULL,
    arrival_note              text        NOT NULL,
    hourly_rate_sen           bigint      NOT NULL,
    helpers                   int         NOT NULL,
    travel_fee_sen            bigint      NOT NULL,
    acceptance_policy         text        NOT NULL CHECK (acceptance_policy IN ('INSTANT', 'REQUEST')),
    minimum_notice_minutes    bigint      NOT NULL,
    buffer_minutes            bigint      NOT NULL,
    acceptance_window_minutes bigint      NOT NULL,
    acceptance_lead_minutes   bigint      NOT NULL,
    total_sen                 bigint      NOT NULL,
    started_at                timestamptz NOT NULL
);

CREATE TABLE reservation (
    id                  text        PRIMARY KEY REFERENCES checkout (id),
    status              text        NOT NULL CHECK (status IN ('REQUESTED', 'RESERVED', 'WITHDRAWN', 'DECLINED', 'EXPIRED')),
    requested_at        timestamptz NOT NULL,
    acceptance_deadline timestamptz,
    ended_at            timestamptz,
    version             bigint      NOT NULL
);

-- Finds the requests no one answered by their deadline (RES-17).
CREATE INDEX reservation_unanswered ON reservation (acceptance_deadline) WHERE status = 'REQUESTED';
