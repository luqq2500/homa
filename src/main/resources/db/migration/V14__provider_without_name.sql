-- A provider is the verified person who runs it, not a business: it has no name of its own. The owner's verified name
-- is on their person row.
ALTER TABLE provider DROP COLUMN name;
