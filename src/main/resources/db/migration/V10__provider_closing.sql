-- A provider can close its account once it has no open reservation (SETUP-8).
ALTER TABLE provider
    ADD COLUMN closed boolean NOT NULL DEFAULT false;

-- The reservations each provider has open, as Reservation tells it. A row is kept after the reservation ends, with open
-- set to false, so an event that arrives late or twice cannot open it again.
CREATE TABLE provider_open_reservation (
    reservation_id text    PRIMARY KEY,
    provider_id    text    NOT NULL,
    open           boolean NOT NULL
);

CREATE INDEX provider_open_reservation_by_provider ON provider_open_reservation (provider_id) WHERE open;
