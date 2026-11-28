-- PostgreSQL @Lob fields are separate large objects; unlink them transactionally
-- when their owning document is removed. Calculation snapshots are retained.
CREATE FUNCTION taxmate_remove_document_large_objects() RETURNS trigger AS $$
BEGIN
    IF OLD.extraction_json IS NOT NULL THEN
        PERFORM lo_unlink(OLD.extraction_json);
    END IF;
    IF OLD.original_ocr_json IS NOT NULL AND OLD.original_ocr_json IS DISTINCT FROM OLD.extraction_json THEN
        PERFORM lo_unlink(OLD.original_ocr_json);
    END IF;
    RETURN OLD;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER taxmate_document_lob_cleanup
    AFTER DELETE ON tax_document
    FOR EACH ROW EXECUTE FUNCTION taxmate_remove_document_large_objects();
