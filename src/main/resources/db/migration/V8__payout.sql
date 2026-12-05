-- Paying providers. A payment can be refunded in part, and the rest is the provider's earning (PAID-4).
ALTER TABLE payment DROP CONSTRAINT payment_status_check;
ALTER TABLE payment
    ADD CONSTRAINT payment_status_check
        CHECK (status IN ('AWAITING_PAYMENT', 'HELD', 'PARTLY_REFUNDED', 'REFUNDED'));

-- What a provider is owed for a reservation: a Completed job's earning, or a fee a customer owes. It keeps the platform
-- fee it was made with (D7, PAID-3), and waits for the Protection Window to end with every report resolved (PAID-2). The
-- version makes the first change recorded win, so a payout is sent once.
CREATE TABLE payout (
    reservation_id         text        PRIMARY KEY,
    provider_id            text        NOT NULL,
    earning_sen            bigint      NOT NULL CHECK (earning_sen > 0),
    platform_fee_basis_pts int         NOT NULL CHECK (platform_fee_basis_pts BETWEEN 0 AND 10000),
    protection_window_end  timestamptz NOT NULL,
    open_reports           int         NOT NULL CHECK (open_reports >= 0),
    status                 text        NOT NULL CHECK (status IN ('WAITING', 'RELEASED', 'RETRYING', 'NEEDS_SUPPORT')),
    version                bigint      NOT NULL
);

-- Finds the payouts whose time has come, and the ones to try again (PAID-2, PAID-6).
CREATE INDEX payout_waiting ON payout (protection_window_end) WHERE status = 'WAITING';
CREATE INDEX payout_retrying ON payout (reservation_id) WHERE status = 'RETRYING';

-- The payout account each provider is paid to, as the Provider context last announced it (SETUP-7).
CREATE TABLE payout_account (
    provider_id text        PRIMARY KEY,
    reference   text        NOT NULL,
    verified    boolean     NOT NULL,
    as_of       timestamptz NOT NULL
);
