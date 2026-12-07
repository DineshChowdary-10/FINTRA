# FINTRA — Personal Finance Management System

FINTRA is a full-stack Personal Finance Management System built with **Java, Spring Boot, Spring Security (JWT), Spring Data JPA (Hibernate), MySQL 8.0, Maven, and React**.

## Project Structure

```text
FINTRA/
├── backend/     # Spring Boot 4.2.0 REST API (Maven)
├── frontend/    # React 19 + Vite 6 SPA (HTML, CSS, JavaScript)
├── docs/        # Architecture notes and database design
└── README.md
```

## Implemented Modules

- **Authentication & Security (JWT):** User registration (with BCrypt password hashing and starter categories), login, `/api/auth/me`, and stateless JWT request filtering.
- **Accounts:** Manage bank, cash, card, savings, and investment accounts with `BigDecimal` precision and soft-archiving.
- **Categories:** Income and expense categories with duplicate protection and safe delete guards.
- **Transactions & Transfers:** Record income, expenses, and same-currency account transfers inside `@Transactional` blocks with atomic balance updates, editing, deletion reversal, filtering, and pagination.
- **Budgets & Analytics:** Monthly category spending limits (`YYYY-MM`) with overspend alerts, category breakdowns, net cashflow KPIs, and 6-month income vs. expense trends.

## Tech Stack

- **Backend:** Java (compiled targeting Java 21), Spring Boot `4.2.0`, Spring Security, Spring Data JPA, Hibernate, Bean Validation, Flyway (`V1__init_schema.sql`)
- **Authentication:** Stateless JWT (`Authorization: Bearer <token>`) with BCrypt
- **Database:** MySQL 8.0 (`DECIMAL(19,2)` for all monetary fields)
- **Frontend:** React 19, Vite 6, React Router, Axios, Lucide Icons, HTML5, CSS3, JavaScript
- **Build & Version Control:** Maven, npm, Git & GitHub

## Prerequisites

1. **Java JDK** (Java 21 LTS or newer)
2. **Maven** (or IntelliJ IDEA bundled Maven)
3. **MySQL Server 8.0** running locally on port `3306`
4. **Node.js (v20+)** and **npm**

## Database Setup (MySQL 8.0)

Run the following SQL in MySQL Workbench or MySQL Shell before starting the backend:

```sql
CREATE DATABASE IF NOT EXISTS fintra_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'fintra_user'@'localhost' IDENTIFIED BY 'CHANGE_ME_STRONG_PASSWORD';
GRANT ALL PRIVILEGES ON fintra_db.* TO 'fintra_user'@'localhost';
FLUSH PRIVILEGES;
```

Copy `backend/.env.example` to `backend/.env` (ignored by Git) and fill in:
- `DB_URL`
- `DB_USERNAME`
- `DB_PASSWORD`
- `JWT_SECRET` (at least 32+ random characters)

## Running Locally

### 1. Run Backend Tests
```powershell
cd backend
mvn test
```

### 2. Start Backend (`http://localhost:8080`)
```powershell
cd backend
mvn spring-boot:run
```

### 3. Start Frontend (`http://localhost:5173`)
```powershell
cd frontend
npm install
npm run dev
```

## API Overview

- `GET /api/health` — Public health check
- `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/me`
- `GET/POST /api/accounts`, `GET/PUT/DELETE /api/accounts/{id}`
- `GET/POST /api/categories`, `PUT/DELETE /api/categories/{id}`
- `GET/POST /api/transactions`, `GET/PUT/DELETE /api/transactions/{id}`
- `GET/POST /api/budgets`, `PUT/DELETE /api/budgets/{id}`
- `GET /api/analytics/summary?monthYear=YYYY-MM`
