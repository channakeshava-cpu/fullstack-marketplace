
CREATE TABLE checkout_idempotency (
                                      id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

                                      user_id BIGINT NOT NULL,

                                      idempotency_key VARCHAR(100) NOT NULL,

                                      order_id BIGINT UNIQUE,

                                      created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                      CONSTRAINT fk_checkout_idempotency_user
                                          FOREIGN KEY (user_id)
                                              REFERENCES users(id)
                                              ON DELETE CASCADE,

                                      CONSTRAINT fk_checkout_idempotency_order
                                          FOREIGN KEY (order_id)
                                              REFERENCES orders(id)
                                              ON DELETE RESTRICT,

                                      CONSTRAINT uq_checkout_idempotency_user_key
                                          UNIQUE (user_id, idempotency_key)
);

CREATE INDEX idx_checkout_idempotency_order_id
    ON checkout_idempotency(order_id);