ALTER TABLE sellers
DROP CONSTRAINT chk_seller_status;

ALTER TABLE sellers
    ADD CONSTRAINT chk_seller_status
        CHECK (
            status IN ('PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED')
            );