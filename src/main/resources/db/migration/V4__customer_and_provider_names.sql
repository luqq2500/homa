-- Homa's words for the people who use it: a Customer reserves, a Provider provides, and both are Users. A homeowner is
-- now a customer, and the person a provider is run by is simply the provider's person.
ALTER TABLE homeowner RENAME TO customer;
ALTER TABLE customer RENAME CONSTRAINT homeowner_pkey TO customer_pkey;
ALTER TABLE customer RENAME CONSTRAINT homeowner_account_key TO customer_account_key;

ALTER TABLE provider RENAME COLUMN owner_id TO person_id;
ALTER TABLE provider RENAME CONSTRAINT provider_owner_id_fkey TO provider_person_id_fkey;
