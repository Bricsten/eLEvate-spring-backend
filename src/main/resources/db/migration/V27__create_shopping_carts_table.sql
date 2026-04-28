CREATE OR REPLACE FUNCTION set_updated_at()
    RETURNS TRIGGER
    LANGUAGE plpgsql
AS
$$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$;

CREATE TABLE shopping_carts
(
    id         UUID        NOT NULL DEFAULT gen_random_uuid(),
    student_id UUID        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_shopping_carts         PRIMARY KEY (id),
    CONSTRAINT fk_shopping_carts_student FOREIGN KEY (student_id)
        REFERENCES users (id)
        ON DELETE CASCADE,
    CONSTRAINT uq_shopping_carts_student UNIQUE (student_id)
);

CREATE INDEX idx_shopping_carts_student_id ON shopping_carts (student_id);

CREATE TRIGGER trg_shopping_carts_updated_at
    BEFORE UPDATE ON shopping_carts
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE cart_items
(
    id             UUID           NOT NULL DEFAULT gen_random_uuid(),
    cart_id        UUID           NOT NULL,
    course_id      UUID           NOT NULL,
    price_snapshot NUMERIC(10, 2) NOT NULL,

    CONSTRAINT pk_cart_items             PRIMARY KEY (id),
    CONSTRAINT fk_cart_items_cart        FOREIGN KEY (cart_id)
        REFERENCES shopping_carts (id)
        ON DELETE CASCADE,
    CONSTRAINT fk_cart_items_course      FOREIGN KEY (course_id)
        REFERENCES courses (id)
        ON DELETE CASCADE,
    CONSTRAINT uq_cart_items_cart_course UNIQUE (cart_id, course_id),
    CONSTRAINT chk_cart_items_price      CHECK (price_snapshot >= 0)
);

CREATE INDEX idx_cart_items_cart_id   ON cart_items (cart_id);
CREATE INDEX idx_cart_items_course_id ON cart_items (course_id);