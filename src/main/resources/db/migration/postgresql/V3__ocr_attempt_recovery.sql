ALTER TABLE tax_document ADD COLUMN extraction_attempt_id varchar(36);
ALTER TABLE tax_document ADD COLUMN extraction_heartbeat_at timestamp(6) with time zone;
ALTER TABLE tax_document ADD COLUMN extraction_error varchar(200);
