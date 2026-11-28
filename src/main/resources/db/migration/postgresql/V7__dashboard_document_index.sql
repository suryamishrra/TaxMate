CREATE INDEX IF NOT EXISTS idx_tax_document_user_uploaded_id ON tax_document (user_id, uploaded_at DESC, id DESC);
