ALTER TABLE public.transactions
    DROP CONSTRAINT IF EXISTS transactions_mode_check;

ALTER TABLE public.transactions
    ADD CONSTRAINT transactions_mode_check
    CHECK (mode IN (
        'FUND_TRANSFER',
        'UPI',
        'CARD',
        'NEFT',
        'RTGS',
        'LOAN_DISBURSEMENT',
        'EMI_REPAYMENT'
    )) NOT VALID;
