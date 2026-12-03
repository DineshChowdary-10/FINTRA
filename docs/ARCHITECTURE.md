# FINTRA Architecture & Database Design

## 1. Layered Backend Architecture

```text
React SPA (frontend/)
   │  HTTP JSON + Authorization: Bearer <JWT>
   ▼
Security Filter Chain (JwtAuthenticationFilter)
   │
   ▼
Controller Layer (com.fintra.controller)   ── Request/Response DTOs + @Valid
   │
   ▼
Service Layer    (com.fintra.service)      ── Business Rules + @Transactional + Ownership Checks
   │
   ▼
Repository Layer (com.fintra.repository)   ── Spring Data JPA / Hibernate
   │
   ▼
MySQL 8.0        (fintra_db)               ── Flyway-managed schema
```

## 2. Core Design Rules

- **Money Precision:** Always use `BigDecimal` in Java and `DECIMAL(19, 2)` in MySQL. Never use `float` or `double`.
- **Ownership Isolation (IDOR Prevention):** Every account, category, transaction, and budget query filters by the authenticated user's `user_id`.
- **Atomic Balance Updates:** Any transaction or transfer between accounts runs inside `@Transactional` so partial balance updates never occur.
- **DTO Separation:** JPA `@Entity` classes are never exposed directly from REST controllers.
- **Zero Secrets in Git:** Database credentials and JWT signing keys come from environment variables.

## 3. Planned Core Tables

- `users`: `id`, `full_name`, `email` (unique), `password_hash`, `created_at`, `updated_at`
- `accounts`: `id`, `user_id`, `name`, `type`, `balance`, `currency`, `archived`, `created_at`
- `categories`: `id`, `user_id`, `name`, `type` (`INCOME` | `EXPENSE`), `created_at`
- `transactions`: `id`, `user_id`, `account_id`, `target_account_id`, `category_id`, `type` (`INCOME` | `EXPENSE` | `TRANSFER`), `amount`, `description`, `transaction_date`, `created_at`
- `budgets`: `id`, `user_id`, `category_id`, `month_year`, `limit_amount`, `created_at`
