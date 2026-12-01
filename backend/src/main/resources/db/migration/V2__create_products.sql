
CREATE TABLE products (
                          id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                          name VARCHAR(150) NOT NULL,
                          description TEXT,
                          price NUMERIC(12, 2) NOT NULL,
                          stock_quantity INTEGER NOT NULL DEFAULT 0,
                          active BOOLEAN NOT NULL DEFAULT TRUE,
                          created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                          CONSTRAINT chk_products_price_nonnegative
                              CHECK (price >= 0),

                          CONSTRAINT chk_products_stock_nonnegative
                              CHECK (stock_quantity >= 0)
);

CREATE INDEX idx_products_active ON products(active);
CREATE INDEX idx_products_name ON products(name);
