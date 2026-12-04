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