-- Existing records remain NULL (legacy); no historical result is recalculated.
ALTER TABLE saved_tax_calculations ADD COLUMN rule_version varchar(80);
ALTER TABLE saved_tax_calculations ADD COLUMN assessment_year varchar(10);
ALTER TABLE saved_tax_calculations ADD COLUMN input_snapshot text;
