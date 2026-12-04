--Create a default category for existing products
INSERT INTO categories(name,description)
VALUES('Uncategorized','Products without an assigned category');

--Add category_id to products
ALTER TABLE products
ADD COLUMN category_id BIGINT;

--Assign existing products to the default category
UPDATE products
SET category_id =(
    SELECT id
    FROM categories
    WHERE name ='Uncategorized'
);

--Make category mandatory
ALTER TABLE products
ADD CONSTRAINT fk_products_category
FOREIGN KEY (category_id)
REFERENCES categories(id);