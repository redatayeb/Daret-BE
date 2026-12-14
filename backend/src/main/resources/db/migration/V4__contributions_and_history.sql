-- Allow reordering payout_order within a transaction without transient duplicate violations
ALTER TABLE membership
    DROP CONSTRAINT uq_membership_group_payout_order;

ALTER TABLE membership
    ADD CONSTRAINT uq_membership_group_payout_order
        UNIQUE (group_id, payout_order) DEFERRABLE INITIALLY DEFERRED;

-- Contribution columns for declaration & confirmation
ALTER TABLE contribution
    ADD COLUMN payment_date DATE,
    ADD COLUMN confirmed_at TIMESTAMPTZ;

UPDATE contribution
SET status = 'CONFIRMED'
WHERE status = 'PAID';

UPDATE contribution
SET status = 'PENDING'
WHERE status = 'LATE';

-- Round payout_date column
ALTER TABLE round
    ADD COLUMN payout_date DATE;

-- Audit trail for contribution status transitions
CREATE TABLE contribution_history (
    id              BIGSERIAL   PRIMARY KEY,
    contribution_id BIGINT      NOT NULL REFERENCES contribution (id) ON DELETE CASCADE,
    from_status     VARCHAR(30) NOT NULL,
    to_status       VARCHAR(30) NOT NULL,
    actor_user_id   BIGINT      NOT NULL REFERENCES users (id),
    reason          VARCHAR(300),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_contribution_history_contribution_id ON contribution_history (contribution_id);
