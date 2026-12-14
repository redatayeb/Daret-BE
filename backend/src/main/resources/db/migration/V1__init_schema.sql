CREATE TABLE users (
    id            BIGSERIAL    PRIMARY KEY,
    full_name     VARCHAR(120) NOT NULL,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    phone         VARCHAR(30),
    role          VARCHAR(30)  NOT NULL DEFAULT 'USER',
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE daret_group (
    id             BIGSERIAL      PRIMARY KEY,
    name           VARCHAR(150)   NOT NULL,
    description    VARCHAR(500),
    monthly_amount NUMERIC(12, 2) NOT NULL CHECK (monthly_amount > 0),
    max_members    INT            NOT NULL CHECK (max_members >= 2),
    status         VARCHAR(30)    NOT NULL DEFAULT 'DRAFT',
    start_date     DATE,
    owner_id       BIGINT         NOT NULL REFERENCES users (id),
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE INDEX idx_daret_group_owner_id ON daret_group (owner_id);
CREATE INDEX idx_daret_group_status ON daret_group (status);

CREATE TABLE membership (
    id           BIGSERIAL   PRIMARY KEY,
    group_id     BIGINT      NOT NULL REFERENCES daret_group (id) ON DELETE CASCADE,
    user_id      BIGINT      NOT NULL REFERENCES users (id),
    payout_order INT         NOT NULL CHECK (payout_order >= 1),
    role         VARCHAR(30) NOT NULL DEFAULT 'MEMBER',
    joined_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_membership_group_user UNIQUE (group_id, user_id),
    CONSTRAINT uq_membership_group_payout_order UNIQUE (group_id, payout_order)
);

CREATE INDEX idx_membership_user_id ON membership (user_id);

CREATE TABLE round (
    id                        BIGSERIAL      PRIMARY KEY,
    group_id                  BIGINT         NOT NULL REFERENCES daret_group (id) ON DELETE CASCADE,
    round_number              INT            NOT NULL CHECK (round_number >= 1),
    beneficiary_membership_id BIGINT         NOT NULL REFERENCES membership (id),
    due_date                  DATE           NOT NULL,
    payout_amount             NUMERIC(12, 2) NOT NULL CHECK (payout_amount > 0),
    status                    VARCHAR(30)    NOT NULL DEFAULT 'PENDING',
    paid_out_at               TIMESTAMPTZ,
    created_at                TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at                TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uq_round_group_number UNIQUE (group_id, round_number)
);

CREATE INDEX idx_round_beneficiary_membership_id ON round (beneficiary_membership_id);

CREATE TABLE contribution (
    id             BIGSERIAL      PRIMARY KEY,
    round_id       BIGINT         NOT NULL REFERENCES round (id) ON DELETE CASCADE,
    membership_id  BIGINT         NOT NULL REFERENCES membership (id),
    amount         NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    status         VARCHAR(30)    NOT NULL DEFAULT 'PENDING',
    paid_at        TIMESTAMPTZ,
    recorded_by_id BIGINT         REFERENCES users (id),
    notes          VARCHAR(300),
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uq_contribution_round_membership UNIQUE (round_id, membership_id)
);

CREATE INDEX idx_contribution_membership_id ON contribution (membership_id);
CREATE INDEX idx_contribution_status ON contribution (status);
