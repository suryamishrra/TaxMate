-- Supports owner/year filtering and stable newest-first dashboard pages.
CREATE INDEX IF NOT EXISTS idx_tax_calc_user_year_created_id ON saved_tax_calculations (user_id, financial_year, created_at DESC, id DESC);
