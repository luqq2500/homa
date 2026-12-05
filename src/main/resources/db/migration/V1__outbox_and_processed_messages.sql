-- Integration events leave a context through the outbox, written in the same transaction as the state change.
-- An event is delivered in-process right after the commit; the relay retries whatever is still undelivered.
CREATE TABLE outbox (
    event_id     text        PRIMARY KEY,
    type         text        NOT NULL,
    payload      text        NOT NULL,
    occurred_at  timestamptz NOT NULL,
    created_at   timestamptz NOT NULL,
    delivered_at timestamptz
);

CREATE INDEX outbox_undelivered ON outbox (created_at) WHERE delivered_at IS NULL;

-- A handler records the events it has handled, so a replay changes nothing. One row per event and consumer,
-- because several contexts can consume the same event.
CREATE TABLE processed_message (
    event_id     text        NOT NULL,
    consumer     text        NOT NULL,
    processed_at timestamptz NOT NULL,
    PRIMARY KEY (event_id, consumer)
);
