-- Legacy calculations retain NULL breakdown; historical amounts are never recalculated.
ALTER TABLE saved_tax_calculations ADD COLUMN breakdown_json text;
