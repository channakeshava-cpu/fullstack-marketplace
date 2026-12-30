# Cart Management Engineering

## 1. Overview

The Cart Management module allows authenticated customers to manage products they intend to purchase.

It provides persistent shopping carts, product quantity management, price calculations, stock validation, and customer-level data isolation.

The module is implemented using Java 21, Spring Boot, Spring Data JPA, Hibernate, and PostgreSQL.

### 1.1 Architecture

The module follows a layered architecture:

- **Controller Layer:** Exposes REST APIs and handles HTTP requests.
- **Service Layer:** Implements cart business logic and transaction management.
- **Repository Layer:** Handles database operations using Spring Data JPA.
- **Entity Layer:** Represents shopping carts and cart items in the database.
- **DTO Layer:** Controls API request validation and response structures.

### 1.2 Core Components

| Component | Responsibility |
|---|---|
| CartController | Handles cart REST endpoints |
| CartService | Implements cart business logic |
| Cart | Represents a customer's shopping cart |
| CartItem | Represents a product inside a cart |
| CartRepository | Manages cart persistence |
| CartItemRepository | Manages cart item persistence |
| AddCartItemRequest | Validates product additions |
| UpdateCartItemRequest | Validates quantity updates |
| CartResponse | Structures cart API responses |

### 1.3 Design Decisions

- Each customer has one persistent shopping cart.
- A cart can contain multiple products.
- The same product cannot appear as multiple rows in one cart.
- Adding an existing product increases its quantity.
- Cart operations do not deduct or reserve inventory.
- Product prices are read from the current product record when calculating cart totals.
- Cart ownership is determined from the authenticated user's identity.
- Cart mutations use database transactions and pessimistic locking for existing carts.

## 2. Database Design

The Cart Management module introduces two database tables through Flyway migration V10.

### 2.1 Carts Table

Stores one shopping cart for each customer.

| Column | Data Type | Description |
|---|---|---|
| id | BIGINT | Primary key |
| user_id | BIGINT | Customer reference; unique |
| created_at | TIMESTAMPTZ | Cart creation timestamp |
| updated_at | TIMESTAMPTZ | Last modification timestamp |

Constraints:
- Primary key on `id`.
- Unique constraint on `user_id`.
- Foreign key references `users(id)`.
- `ON DELETE CASCADE` removes the cart when its user is deleted.

### 2.2 Cart Items Table

Stores individual products and quantities belonging to a cart.

| Column | Data Type | Description |
|---|---|---|
| id | BIGINT | Primary key |
| cart_id | BIGINT | Reference to cart |
| product_id | BIGINT | Reference to product |
| quantity | INTEGER | Requested quantity |
| created_at | TIMESTAMPTZ | Item creation timestamp |
| updated_at | TIMESTAMPTZ | Last modification timestamp |

Constraints:
- Primary key on `id`.
- Foreign key references `carts(id)`.
- Foreign key references `products(id)`.
- Quantity must be greater than zero.
- Unique constraint on `(cart_id, product_id)`.
- Indexes on `cart_id` and `product_id`.
- Cart deletion cascades to its cart items.
- Product deletion cascades to its cart items.

### 2.3 Entity Relationships

The database relationships are:

- One User has one Cart.
- One Cart has multiple CartItems.
- Each CartItem references one Product.
- A product can appear in multiple customers' carts.

Conceptual relationship:

```text
USER
 |
 | 1:1
 |
 CART
 |
 | 1:N
 |
 CART_ITEM
 |
 | N:1
 |
PRODUCT
```

### 2.4 Database Design Considerations

- The unique `user_id` constraint enforces one cart per customer.
- The unique `(cart_id, product_id)` constraint prevents duplicate product rows within a cart.
- Database-level quantity validation protects against invalid values.
- Foreign keys maintain referential integrity.
- Indexes support efficient cart and product lookups.
- Cart item deletion does not modify product inventory.

## 3. Business Logic and API Endpoints

### 3.1 Cart Retrieval

**GET `/api/cart`**

Retrieves the authenticated customer's cart.

Responsibilities:
- Identifies the customer using the JWT authentication context.
- Retrieves the customer's existing cart.
- Creates an empty cart if one does not exist.
- Returns cart items, current product prices, subtotals, available stock, and total amount.

### 3.2 Add Product to Cart

**POST `/api/cart/items`**

Request:

```json
{
  "productId": 3,
  "quantity": 2
}
```

Responsibilities:
- Validates the requested product.
- Rejects nonexistent products.
- Rejects inactive products.
- Checks available stock.
- Adds the product if it is not already present.
- Increases the existing quantity if the product is already present.
- Rejects quantities exceeding available stock.

### 3.3 Update Cart Item

**PUT `/api/cart/items/{cartItemId}`**

Request:

```json
{
  "quantity": 5
}
```

Responsibilities:
- Locates the item within the authenticated customer's cart.
- Validates the requested quantity.
- Checks product availability and stock.
- Updates the existing cart item.
- Recalculates the cart total.

### 3.4 Remove Cart Item

**DELETE `/api/cart/items/{cartItemId}`**

Responsibilities:
- Locates the item within the customer's cart.
- Removes the item.
- Returns the updated cart.

### 3.5 Clear Cart

**DELETE `/api/cart`**

Responsibilities:
- Removes all items from the authenticated customer's cart.
- Preserves the cart record.
- Returns an empty cart with a zero total.

### 3.6 API Response Structure

Example:

```json
{
  "cartId": 1,
  "items": [
    {
      "cartItemId": 1,
      "productId": 3,
      "productName": "Mechanical Keyboard",
      "unitPrice": 2499.00,
      "quantity": 2,
      "subtotal": 4998.00,
      "availableStock": 19,
      "active": true
    }
  ],
  "totalAmount": 4998.00
}
```

### 3.7 HTTP Status Codes

| HTTP Status | Meaning |
|---|---|
| 200 OK | Cart retrieval, update or deletion successful |
| 201 Created | Product successfully added |
| 400 Bad Request | Invalid request or quantity |
| 401 Unauthorized | Missing or invalid authentication |
| 403 Forbidden | Insufficient role permissions |
| 404 Not Found | Product or cart item does not exist |
| 409 Conflict | Insufficient stock or inactive product |

### 3.8 Business Rules

1. Only authenticated customers with the CUSTOMER role can access cart endpoints.
2. Each customer has an independent cart.
3. Duplicate product additions merge quantities.
4. Product quantity must be at least one.
5. Cart quantity cannot exceed currently available stock.
6. Inactive products cannot be added or updated.
7. Cart operations do not deduct inventory.
8. Product prices are retrieved from the current product record.
9. Cart item ownership is verified before modification.
10. Cart totals are calculated using `BigDecimal`.


## 4. Security, Transactions and Concurrency

### 4.1 Authentication and Authorization

Cart endpoints are protected using Spring Security and JWT authentication.

- Customers must provide a valid JWT bearer token.
- Cart endpoints require the CUSTOMER role.
- Customer identity is obtained from the authenticated security context.
- The API does not accept customer IDs from client requests to identify cart ownership.
- Customers cannot access or modify another customer's cart.
- Accounts without the required role receive HTTP 403 Forbidden.
- Unauthenticated requests receive HTTP 401 Unauthorized.

### 4.2 Transaction Management

Cart mutations are managed using Spring's `@Transactional` support.

Transactional operations include:
- Adding products.
- Updating quantities.
- Removing individual items.
- Clearing the cart.

This ensures that database changes within an operation are committed or rolled back together when an exception occurs.

### 4.3 Concurrency Control

The Cart Management module uses pessimistic write locking for existing carts.

The repository method `findByUserIdForUpdate()` acquires a database-level write lock on the customer's cart.

This serializes concurrent modifications to an existing cart and helps prevent conflicting updates.

**Known limitation:** When two requests attempt to create a cart for the same customer simultaneously, no existing cart row is available to lock. The unique database constraint on `user_id` prevents duplicate carts, but a dedicated first-time creation race-handling strategy is still required.

### 4.4 Inventory Consistency

Adding or updating cart items does not reserve or deduct stock.

Stock is checked against the currently available product quantity when cart operations occur.

Checkout must perform authoritative stock validation again because inventory may change after an item is added to the cart.

### 4.5 Price Calculation

- Product prices are retrieved from the Product entity.
- Item subtotal is calculated as unit price multiplied by quantity.
- Cart total is calculated by summing item subtotals.
- Monetary calculations use Java `BigDecimal` to avoid floating-point precision problems.

## 5. Integration Testing

Cart functionality is tested using Spring Boot integration tests, MockMvc, and Testcontainers with PostgreSQL 18.

The tests exercise the REST API and verify persisted database state.

### 5.1 Test Coverage

| Test Scenario | Expected Result |
|---|---|
| Create and retrieve empty cart | Successful |
| Add product | Successful |
| Merge duplicate products | Quantities combined |
| Add quantity exceeding stock | HTTP 409 |
| Update cart item quantity | Successful |
| Remove cart item | Successful |
| Clear entire cart | Empty cart |
| Add zero quantity | HTTP 400 |
| Add nonexistent product | HTTP 404 |
| Add inactive product | HTTP 409 |
| Customer cart isolation | Separate carts |
| Unauthenticated access | HTTP 401 |
| Admin-only access | HTTP 403 |

### 5.2 Test Environment

- Java 21
- Spring Boot Test
- MockMvc
- Testcontainers
- PostgreSQL 18
- Maven Surefire

### 5.3 Test Results

Cart integration test execution:

- Total tests: 13
- Passed: 13
- Failures: 0
- Errors: 0
- Skipped: 0

Full backend verification using `mvn clean verify` completed successfully.

### 5.4 Continuous Integration

The backend GitHub Actions CI workflow executes Maven verification on pushes and pull requests targeting the main branch.

The Cart Management integration tests are included in this automated backend verification process.
