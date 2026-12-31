# Checkout Engineering

## 1. Overview

The Checkout module converts a customer's shopping cart into an order while maintaining inventory consistency and preventing duplicate order creation.

The implementation uses Spring Boot, Spring Data JPA, PostgreSQL and transactional database operations.

## 2. Checkout API

**Endpoint:** `POST /api/checkout`

**Authorization:** CUSTOMER role required.

**Request header:**

`Idempotency-Key: <unique-client-generated-key>`

No request body is required. Checkout uses the authenticated customer's persisted cart.

**Successful response:** HTTP 201 Created with an OrderResponse.

## 3. Checkout Workflow

1. Validate the idempotency key.
2. Identify the authenticated customer.
3. Lock the customer's cart.
4. Check for an existing successful checkout using the idempotency key.
5. Reject an empty cart.
6. Register the checkout attempt.
7. Convert cart items into order item requests.
8. Create the order through OrderService.
9. Validate product availability and inventory.
10. Deduct inventory.
11. Associate the idempotency record with the created order.
12. Clear the cart.
13. Commit the transaction.

## 4. Transaction Management

Checkout uses `@Transactional`.

Order creation joins the checkout transaction through Spring's default REQUIRED propagation.

If checkout fails, database changes are rolled back. The customer's cart remains intact and inventory is not deducted.

## 5. Concurrency Control

The checkout process uses pessimistic write locking on the customer's cart.

Product rows are also locked during order creation.

Product IDs are processed in sorted order to reduce deadlock risk.

These mechanisms help prevent concurrent checkout requests from creating duplicate orders or overselling inventory.

## 6. Idempotency

The `checkout_idempotency` table stores:

- Customer ID
- Idempotency key
- Associated order ID
- Creation timestamp

A unique constraint on `(user_id, idempotency_key)` ensures that the same customer cannot register the same key more than once.

A successful retry returns the original order instead of creating another one.

Different customers can independently use the same key.

## 7. Error Handling

| Scenario | HTTP status |
|---|---:|
| Successful checkout | 201 |
| Empty cart | 409 |
| Insufficient inventory | 409 |
| Missing or invalid key | 400 |
| Inactive product | 400 |
| Unauthenticated request | 401 |
| Unauthorized role | 403 |

## 8. Automated Integration Testing

CheckoutIntegrationTest currently contains nine test cases:

1. Successful checkout.
2. Retry with the same idempotency key.
3. Insufficient stock preserves the cart.
4. Empty cart rejection.
5. Inactive product rejection.
6. Same key used by different customers.
7. Missing idempotency key rejection.
8. Blank idempotency key rejection.
9. Concurrent duplicate checkout requests.

Latest result: **9 tests passed, 0 failures, 0 errors.**

## 9. Future Improvements

- Payment gateway integration.
- Multi-seller checkout and seller-specific suborders.
- Payment authorization and capture workflows.
- Checkout observability and metrics.
- More extensive concurrency and failure-injection testing.