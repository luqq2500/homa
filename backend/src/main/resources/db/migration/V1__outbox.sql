-- Integration events are written here in the same transaction as the change that caused them (plan 3.3),
-- then dispatched in-process after commit, and again by a sweep if the process stopped in between.
create table outbox (
    seq           bigint generated always as identity primary key,
    event_id      uuid        not null unique,
    event_type    text        not null,
    payload       jsonb       not null,
    occurred_at   timestamptz not null,
    created_at    timestamptz not null default now(),
    dispatched_at timestamptz,
    attempts      integer     not null default 0,
    last_error    text
);

create index outbox_pending on outbox (seq) where dispatched_at is null;

-- Delivery is at least once, so every handler records the events it has processed, in its own transaction.
create table processed_events (
    handler      text        not null,
    event_id     uuid        not null,
    processed_at timestamptz not null default now(),
    primary key (handler, event_id)
);
