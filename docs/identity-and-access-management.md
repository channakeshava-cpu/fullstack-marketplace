# Identity and Access Management (IAM)

## 1. Overview

Implemented authentication, authorization and resource ownership controls for the e-commerce marketplace using Spring Security and JWT.

## 2. Authentication

- User registration and login.
- BCrypt password hashing.
- JWT-based stateless authentication.
- 30-minute JWT expiration.
- Signed JWT validation.
- Current user roles loaded from the database on authenticated requests.

## 3. Authorization

Implemented three roles:

- CUSTOMER
- SELLER
- ADMIN

Endpoint-level and method-level authorization are enforced using Spring Security and `@PreAuthorize`.

## 4. Seller Management

Implemented seller application workflows:

- Seller registration.
- Admin approval.
- Admin rejection.
- Admin suspension.
- Seller role assignment and revocation.

Only approved sellers can manage their own products.

## 5. Resource Ownership

### Products
- Sellers can create, update and delete their own products.
- Sellers cannot modify products belonging to other sellers.
- Sellers cannot modify legacy products without seller ownership.
- Admins can manage products across sellers.

### Orders
- Orders are associated with the authenticated customer.
- Customers can only view and cancel their own orders.
- Admins can view all orders and manage shipping and delivery.

## 6. Automated Testing

Integration tests use Spring Boot, MockMvc and PostgreSQL Testcontainers.

| Test suite | Tests |
|---|---:|
| Authentication | 6 |
| JWT Security | 9 |
| Seller Integration | 14 |
| Product Ownership | 14 |
| Order Ownership | 11 |
| Other tests | 3 |
| **Total** | **57** |

Result: 57 passed, 0 failures, 0 errors.

## 7. Security Configuration

- Stateless session management.
- CSRF disabled for the stateless bearer-token API.
- JWT authentication filter.
- Unauthorized requests return 401.
- Forbidden requests return 403.
- Role revocation is reflected on subsequent requests.

## 8. Future Improvements

- Refresh-token lifecycle and revocation.
- Rate limiting and brute-force protection.
- Security audit logging.
- More comprehensive negative and concurrency tests.
- Production secret management.
