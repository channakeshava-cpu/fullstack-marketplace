# Development Log

This document records verified project milestones and significant engineering decisions.

## Milestone 1 — Project Initialization

**Status:** Completed

- Created a monorepo containing `backend/` and `frontend/`.
- Initialized Git and created the `main` branch.
- Added a root `.gitignore`.
- Published the initial commit to GitHub.

## Milestone 2 — Backend and Database Setup

**Status:** Completed

- Set up the Spring Boot backend.
- Configured PostgreSQL database connectivity.
- Added Flyway migration `V1__create_users.sql`.
- Verified that the initial database migration succeeded.
- Configured the backend to run on port `8081`.

## Milestone 3 — Frontend and Backend Connectivity

**Status:** Completed

- Created the React application using Vite.
- Configured the API base URL using `VITE_API_BASE_URL`.
- Added a reusable API request helper.
- Implemented `GET /api/test` for connectivity testing.
- Verified that the frontend can communicate with the backend.

## Milestone 4 — GitHub and Project Documentation

**Status:** In progress

- Published the initial project commit.
- Added the root `README.md`.
- Created `docs/architecture.md`.
- Created `docs/development-log.md`.

## Engineering Practices

- Use Git commits to record meaningful changes.
- Keep credentials and secrets out of source control.
- Verify changes before moving to the next milestone.
- Document architectural decisions and important technical challenges.
- Update this log as milestones are completed and tested.

## Upcoming Work

- Finalize and publish the documentation.
- Review the backend package structure.
- Design the first actual marketplace feature before implementing it.
- Add automated tests as application functionality grows.

## Product Management API — December 2026

### Implemented
- Created Product entity and PostgreSQL migration.
- Implemented ProductRepository using Spring Data JPA.
- Implemented ProductService with CRUD operations.
- Added ProductRequest and ProductResponse DTOs.
- Implemented ProductController with REST endpoints.
- Added request validation using Jakarta Validation.
- Implemented global exception handling for:
    - Product not found (404)
    - Invalid request data (400)
    - Unexpected exceptions (500)
- Added automatic createdAt and updatedAt timestamp management using JPA lifecycle callbacks.
- Tested product creation, retrieval, updating, deletion, and validation through PowerShell HTTP requests.

### Verification
- Maven compilation successful.
- Product CRUD endpoints tested.
- Structured JSON error responses verified.
- Timestamp behaviour verified.

### Next
Continue with the remaining foundation-stage backend features.


Pagination & Sorting
Implemented

- Page and size support
- Ascending and descending sorting
- Sorting field allowlist
- Input validation
- HTTP 400 error handling
- Runtime API tests


Derived query methods for keyword, price and active-status filtering.



JPA Specifications using hasKeyword(), hasPriceBetween() and hasActiveStatus().



Dynamic filter combination using .and().



Advanced search endpoint: GET /api/products/advanced-search.



Pagination and sorting support.



Validation for price ranges and pagination parameters.



Successful tests for combined filters and optional filters.

### Database Relationships & JPA Entity Mapping

**Completed: December 4, 2026**

Implemented a bidirectional One-to-Many / Many-to-One relationship between Category and Product.

**Database changes**
- Created the `categories` table using Flyway V3.
- Added `category_id` to the `products` table using Flyway V4.
- Added a foreign key constraint referencing `categories(id)`.
- Migrated existing products to the default `Uncategorized` category.

**Backend implementation**
- Created Category entity and CategoryRepository.
- Implemented `@OneToMany` and `@ManyToOne` mappings.
- Configured lazy loading and relationship ownership.
- Created CategoryRequest and CategoryResponse DTOs.
- Implemented CategoryService and CategoryController.
- Added category assignment to product creation and updating.
- Updated ProductResponse to include categoryId and categoryName.
- Added validation for nonexistent category IDs.

**API testing**
- Created and retrieved categories successfully.
- Created products with valid category IDs.
- Retrieved products with category information.
- Updated a product's category successfully.
- Verified that nonexistent category IDs return HTTP 400.

**Status:** Core Category–Product relationship implementation completed and tested.

### Optimistic Locking & Concurrent Stock Management

**Date:** December 5, 2026

Implemented optimistic locking to prevent concurrent product updates and inventory overselling.

**Implementation:**
- Added a `version` column to the products table using Flyway migration V5.
- Added JPA `@Version` to the Product entity.
- Implemented stock purchasing functionality in ProductService.
- Added quantity validation and insufficient-stock protection.
- Used `saveAndFlush()` to trigger database updates.
- Added HTTP 409 Conflict handling for optimistic-locking failures.
- Created a purchase endpoint: `POST /api/products/{id}/purchase`.

**Testing:**
- Successful purchase reduced stock from 20 to 17.
- Insufficient-stock purchase was rejected with HTTP 400.
- Verified rejected purchases did not modify stock or version.
- Executed two concurrent purchase requests.
- One request succeeded; the other received HTTP 409 Conflict.
- Verified that only one unit was deducted and the version incremented from 2 to 3.

**Result:** Successfully implemented and tested optimistic locking to protect inventory from conflicting concurrent updates.


### JPA Performance Optimization & Query Validation - December 13, 2026

**Completed:**

- Implemented reusable pagination and sorting validation using `createPageable()`.
- Applied consistent validation across product listing, search, filtering, and advanced-search endpoints.
- Optimized lazy relationship fetching using JPA `@EntityGraph`.
- Eliminated N+1 category queries in tested product listing, keyword search, price filtering, and advanced-search paths.
- Implemented interface-based projections, constructor-based DTO projections, and dynamic projections.
- Configured Spring Data page serialization using `VIA_DTO`.
- Studied PostgreSQL indexes, composite indexes, index selectivity, and query execution plans.
- Practiced `EXPLAIN ANALYZE` and inspected PostgreSQL index usage statistics.

**Verification:**
- Maven compilation successful.
- API pagination, sorting, search, and filtering tests successful.
- Hibernate SQL logs verified category joins in tested endpoints.
- PostgreSQL query plans inspected.

## Milestone: Order Management

**Status:** Completed implementation and manual API verification

### Implemented
- Order creation with item-level price snapshots and total calculation.
- Order retrieval by ID and customer ID.
- Paginated and sorted order listing.
- Dynamic order status filtering: PLACED, SHIPPED, DELIVERED and CANCELLED.
- Order cancellation with inventory restoration.
- Order lifecycle transitions:
  - PLACED → SHIPPED
  - SHIPPED → DELIVERED
  - PLACED → CANCELLED
- Validation of order requests, product IDs, user IDs and quantities.
- Conflict handling for invalid lifecycle transitions.
- Transactional inventory updates.

### Verification
- Successful order creation and retrieval.
- Invalid request validation returned HTTP 400.
- Invalid status transitions returned HTTP 409.
- Status filtering and pagination verified through Postman.
- Cancellation restored stock correctly.
- Repeated cancellation did not restore stock a second time.
- Database state verified using PostgreSQL.
- `mvnw clean verify` completed successfully.

### Technologies
Java 21, Spring Boot, Spring Data JPA, Hibernate, PostgreSQL, Flyway, Maven and Postman.