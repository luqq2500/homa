-- Slice 7: rating Homa and the compliance duties.

-- Feedback: the reservations that were marked Completed, and what their parties think of Homa (RATE-1). The
-- customer's account is dropped when the customer's data is erased.
CREATE TABLE feedback_completed_reservation (
    reservation_id   text        PRIMARY KEY,
    customer_id      text        NOT NULL,
    customer_account text,
    provider_account text        NOT NULL,
    completed_at     timestamptz NOT NULL
);
CREATE INDEX feedback_completed_reservation_by_customer ON feedback_completed_reservation (customer_id);

CREATE TABLE feedback_homa_rating (
    reservation_id text        NOT NULL REFERENCES feedback_completed_reservation (reservation_id),
    party          text        NOT NULL CHECK (party IN ('CUSTOMER', 'PROVIDER')),
    stars          integer     NOT NULL CHECK (stars BETWEEN 1 AND 5),
    comment        text,
    rated_at       timestamptz NOT NULL,
    PRIMARY KEY (reservation_id, party)
);

-- Payment: the Ledger of money in and out, kept for 7 years. A line holds only IDs and an amount: no name, address or
-- identity number. It is append-only: Postgres refuses to change or delete a line (Compliance).
CREATE TABLE ledger_entry (
    id             text        PRIMARY KEY,
    kind           text        NOT NULL CHECK (kind IN ('PAYMENT_HELD', 'REFUND_SENT', 'PAYOUT_SENT')),
    reservation_id text        NOT NULL,
    amount_sen     bigint      NOT NULL CHECK (amount_sen > 0),
    recorded_at    timestamptz NOT NULL
);
CREATE INDEX ledger_entry_by_reservation ON ledger_entry (reservation_id);

CREATE FUNCTION ledger_entry_is_append_only() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'The Ledger is append-only: a line cannot be changed or deleted';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER ledger_entry_append_only
    BEFORE UPDATE OR DELETE ON ledger_entry
    FOR EACH ROW EXECUTE FUNCTION ledger_entry_is_append_only();

-- Reservation: the reports that are open about each reservation, as Support announced them. A reservation in one keeps its
-- personal data (Compliance: retention).
CREATE TABLE reservation_open_report (
    report_id      text PRIMARY KEY,
    reservation_id text NOT NULL
);
CREATE INDEX reservation_open_report_by_reservation ON reservation_open_report (reservation_id);

-- Chat: the reports that are open about each reservation. A reservation's chat in one is kept (Compliance: retention).
CREATE TABLE chat_open_report (
    report_id      text PRIMARY KEY,
    reservation_id text NOT NULL
);
CREATE INDEX chat_open_report_by_reservation ON chat_open_report (reservation_id);

-- Provider: when a person stopped being on any team, and when their identity data was removed. Homa keeps it for twelve
-- months after they left (Compliance: retention). A purged person keeps no name, number or photo; the record of who opened
-- their number stays.
ALTER TABLE person
    ADD COLUMN left_at   timestamptz,
    ADD COLUMN purged_at timestamptz;
CREATE INDEX person_left ON person (left_at) WHERE left_at IS NOT NULL AND purged_at IS NULL;
