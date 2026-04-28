CREATE TABLE payments
(
    id                        UUID           NOT NULL DEFAULT gen_random_uuid(),
    student_id                UUID           NOT NULL,
    stripe_payment_intent_id  VARCHAR(255),
    stripe_session_id         VARCHAR(255),
    status                    VARCHAR(50)    NOT NULL DEFAULT 'PENDING',
    currency                  VARCHAR(10)    NOT NULL DEFAULT 'USD',
    amount                    NUMERIC(10, 2) NOT NULL,
    created_at                TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at                TIMESTAMPTZ    NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_payments                       PRIMARY KEY (id),
    CONSTRAINT fk_payments_student               FOREIGN KEY (student_id)
        REFERENCES users (id)
        ON DELETE RESTRICT,
    CONSTRAINT uq_payments_stripe_intent         UNIQUE (stripe_payment_intent_id),
    CONSTRAINT uq_payments_stripe_session        UNIQUE (stripe_session_id),
    CONSTRAINT chk_payments_amount               CHECK (amount > 0),
    CONSTRAINT chk_payments_status               CHECK (status IN (
        'PENDING', 'SUCCEEDED', 'FAILED', 'REFUNDED', 'CANCELLED'
    ))
);

CREATE INDEX idx_payments_student_id  ON payments (student_id);
CREATE INDEX idx_payments_status      ON payments (status);
CREATE INDEX idx_payments_created_at  ON payments (created_at DESC);

CREATE INDEX idx_payments_pending ON payments (created_at)
    WHERE status = 'PENDING';