ALTER TABLE payments
    ADD COLUMN cart_id UUID;

ALTER TABLE payments
    ADD CONSTRAINT fk_payments_cart
        FOREIGN KEY (cart_id)
            REFERENCES shopping_carts(id);