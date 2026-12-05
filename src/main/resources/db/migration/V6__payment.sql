-- The Payment context. One payment for each checkout: the first confirmed payment counts and is held, and every later
-- one is refunded in full (RES-13, PAID-1). The version makes the first change recorded win when two race.
CREATE TABLE payment (
    checkout_id      text        PRIMARY KEY,
    customer_account text        NOT NULL,
    amount_sen       bigint      NOT NULL CHECK (amount_sen > 0),
    status           text        NOT NULL CHECK (status IN ('AWAITING_PAYMENT', 'HELD', 'REFUNDED')),
    counted          text,
    confirmed_at     timestamptz,
    version          bigint      NOT NULL
);

-- Every payment the payment provider confirmed, so the same one told twice is recognised (RES-13).
CREATE TABLE payment_confirmation (
    reference   text PRIMARY KEY,
    checkout_id text NOT NULL REFERENCES payment (checkout_id)
);
