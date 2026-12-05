-- The Homeowner context: a registered customer is one Google or Apple account, named like GOOGLE:1234.
CREATE TABLE homeowner (
    id                text        PRIMARY KEY,
    account           text        NOT NULL UNIQUE,
    name              text        NOT NULL,
    address           text        NOT NULL,
    city              text        NOT NULL,
    arrival_note      text        NOT NULL,
    photo_key         text,
    terms_version     text        NOT NULL,
    terms_agreed_at   timestamptz NOT NULL
);
