CREATE TABLE notification (
    id           BIGSERIAL    PRIMARY KEY,
    user_id      BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type         VARCHAR(40)  NOT NULL,
    title        VARCHAR(180) NOT NULL,
    message      VARCHAR(500) NOT NULL,
    group_id     BIGINT       REFERENCES daret_group (id) ON DELETE SET NULL,
    reference_id BIGINT,
    read_at      TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    dedup_key    VARCHAR(120)
);

CREATE INDEX idx_notification_user_read_created
    ON notification (user_id, read_at, created_at DESC);

CREATE UNIQUE INDEX uq_notification_dedup_key
    ON notification (dedup_key)
    WHERE dedup_key IS NOT NULL;

CREATE TABLE scheduler_lock (
    name       VARCHAR(64)  PRIMARY KEY,
    lock_until TIMESTAMPTZ  NOT NULL,
    locked_at  TIMESTAMPTZ  NOT NULL,
    locked_by  VARCHAR(128) NOT NULL
);
