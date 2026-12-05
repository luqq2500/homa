-- The Provider context: people (owners and helpers), providers with their team and payout account, offerings and
-- calendars. Identity numbers are stored encrypted; the hash lets Homa recognise a person without reading the number.
CREATE TABLE person (
    id                        text        PRIMARY KEY,
    name                      text        NOT NULL,
    identity_number_encrypted text        NOT NULL,
    identity_number_hash      text        NOT NULL UNIQUE,
    verified_at               timestamptz NOT NULL,
    privacy_notice_agreed_at  timestamptz NOT NULL,
    photo_key                 text        NOT NULL,
    pending_photo_key         text
);

-- Every time a Support agent opened a person's number. Append-only: the position keeps the order.
CREATE TABLE person_number_view (
    person_id text        NOT NULL REFERENCES person (id),
    position  integer     NOT NULL,
    agent_id  text        NOT NULL,
    viewed_at timestamptz NOT NULL,
    PRIMARY KEY (person_id, position)
);

CREATE TABLE provider (
    id                       text    PRIMARY KEY,
    name                     text    NOT NULL,
    owner_id                 text    NOT NULL REFERENCES person (id),
    sign_in_provider         text    NOT NULL,
    sign_in_subject          text    NOT NULL,
    payout_account_reference text,
    payout_account_verified  boolean,
    UNIQUE (sign_in_provider, sign_in_subject)
);

CREATE TABLE provider_helper (
    provider_id text    NOT NULL REFERENCES provider (id),
    person_id   text    NOT NULL REFERENCES person (id),
    status      text    NOT NULL,
    position    integer NOT NULL,
    PRIMARY KEY (provider_id, person_id)
);

CREATE TABLE offering (
    provider_id              text    PRIMARY KEY REFERENCES provider (id),
    jobs                     jsonb   NOT NULL,
    tools                    jsonb   NOT NULL,
    cities                   jsonb   NOT NULL,
    hourly_rate_sen          bigint  NOT NULL,
    travel_fee_sen           bigint  NOT NULL,
    working_hours            jsonb,
    acceptance_policy        text    NOT NULL,
    minimum_notice_minutes   bigint  NOT NULL,
    buffer_minutes           bigint  NOT NULL,
    minimum_helpers          integer NOT NULL,
    minimum_duration_minutes bigint  NOT NULL
);

CREATE INDEX offering_cities ON offering USING gin (cities);

CREATE TABLE calendar_sync (
    provider_id    text        PRIMARY KEY REFERENCES provider (id),
    connections    jsonb       NOT NULL,
    busy           jsonb       NOT NULL,
    last_synced_at timestamptz,
    failing        boolean     NOT NULL
);

-- Homa's presets of jobs, tools and cities, which providers choose from (OFFER-1).
CREATE TABLE preset (
    kind text NOT NULL CHECK (kind IN ('job', 'tool', 'city')),
    name text NOT NULL,
    PRIMARY KEY (kind, name)
);

INSERT INTO preset (kind, name) VALUES
    ('job', 'kitchen cleaning'),
    ('job', 'bathroom cleaning'),
    ('job', 'laundry folding'),
    ('job', 'deep cleaning'),
    ('tool', 'vacuum cleaner'),
    ('tool', 'mop'),
    ('city', 'Salak Tinggi'),
    ('city', 'Cyberjaya'),
    ('city', 'Putrajaya'),
    ('city', 'Shah Alam');
