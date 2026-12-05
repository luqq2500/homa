-- Chats (CHAT-1 to CHAT-5): an Enquiry a customer starts with a provider, and a chat for each reservation. A reservation
-- chat is named after its reservation, so it exists once. A chat stops taking messages from read_only_from; an Enquiry
-- never does.
CREATE TABLE chat (
    id             text        PRIMARY KEY,
    kind           text        NOT NULL CHECK (kind IN ('ENQUIRY', 'RESERVATION')),
    customer_id    text        NOT NULL,
    provider_id    text        NOT NULL,
    reservation_id text,
    read_only_from timestamptz,
    version        bigint      NOT NULL,
    CHECK ((kind = 'RESERVATION') = (reservation_id IS NOT NULL))
);

-- A customer has one Enquiry with a provider (CHAT-1).
CREATE UNIQUE INDEX chat_one_enquiry_per_customer_and_provider ON chat (customer_id, provider_id) WHERE kind = 'ENQUIRY';
CREATE INDEX chat_by_customer ON chat (customer_id);
CREATE INDEX chat_by_provider ON chat (provider_id);

CREATE TABLE chat_message (
    chat_id text        NOT NULL REFERENCES chat (id) ON DELETE CASCADE,
    seq     int         NOT NULL,
    author  text        NOT NULL CHECK (author IN ('CUSTOMER', 'PROVIDER')),
    text    text        NOT NULL,
    photo   text,
    sent_at timestamptz NOT NULL,
    PRIMARY KEY (chat_id, seq)
);

-- Who the customers and providers are, as Customer and Provider announce them, so Chat can tell who is speaking.
CREATE TABLE chat_customer (
    customer_id text PRIMARY KEY,
    account     text NOT NULL UNIQUE
);

CREATE TABLE chat_provider (
    provider_id text        PRIMARY KEY,
    account     text        NOT NULL UNIQUE,
    reservable  boolean     NOT NULL,
    as_of       timestamptz NOT NULL
);
