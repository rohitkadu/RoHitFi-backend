ALTER TABLE public.loans
    ADD COLUMN IF NOT EXISTS approved_by_manager_id BIGINT,
    ADD COLUMN IF NOT EXISTS disbursed_by_manager_id BIGINT,
    ADD COLUMN IF NOT EXISTS review_remark VARCHAR(500),
    ADD COLUMN IF NOT EXISTS disbursed_at TIMESTAMP WITHOUT TIME ZONE;
