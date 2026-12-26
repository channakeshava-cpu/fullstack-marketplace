CREATE TABLE sellers (
                         id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

                         user_id BIGINT NOT NULL UNIQUE,

                         store_name VARCHAR(150) NOT NULL UNIQUE,

                         status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

                         created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                         CONSTRAINT fk_sellers_user
                             FOREIGN KEY (user_id)
                                 REFERENCES users(id),

                         CONSTRAINT chk_seller_status
                             CHECK (status IN ('PENDING', 'APPROVED', 'SUSPENDED'))
);

ALTER TABLE products
    ADD COLUMN seller_id BIGINT;

ALTER TABLE products
    ADD CONSTRAINT fk_products_seller
        FOREIGN KEY (seller_id)
            REFERENCES sellers(id);

CREATE INDEX idx_products_seller_id
    ON products(seller_id);