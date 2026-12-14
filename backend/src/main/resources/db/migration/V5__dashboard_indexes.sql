CREATE INDEX IF NOT EXISTS idx_contribution_membership_status
    ON contribution (membership_id, status);

CREATE INDEX IF NOT EXISTS idx_contribution_round_status
    ON contribution (round_id, status);

CREATE INDEX IF NOT EXISTS idx_round_group_status_due_date
    ON round (group_id, status, due_date);

CREATE INDEX IF NOT EXISTS idx_round_beneficiary_status
    ON round (beneficiary_membership_id, status);
