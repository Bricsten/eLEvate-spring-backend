ALTER TABLE payments ADD COLUMN IF NOT EXISTS cart_id UUID;

UPDATE payments p
SET cart_id = (
    SELECT sc.id
    FROM shopping_carts sc
    WHERE sc.user_id = p.user_id
    ORDER BY sc.created_at DESC
    LIMIT 1
    )
WHERE p.cart_id IS NULL;

DELETE FROM payments WHERE cart_id IS NULL;

ALTER TABLE payments ALTER COLUMN cart_id SET NOT NULL;

ALTER TABLE payments DROP CONSTRAINT IF EXISTS fk_payments_cart;

ALTER TABLE payments
    ADD CONSTRAINT fk_payments_cart
        FOREIGN KEY (cart_id) REFERENCES shopping_carts(id);