# FINTRA — Personal Finance Management System

FINTRA is a full-stack Personal Finance Management System built with **Java, Spring Boot, Spring Security (JWT), Spring Data JPA (Hibernate), MySQL 8.0, Maven, and React**.

## Project Structure

```text
FINTRA/
├── backend/     # Spring Boot REST API (Maven)
├── frontend/    # React + Vite SPA (HTML, CSS, JavaScript)
├── docs/        # Architecture notes, database design, and API docs
└── README.md
```

## Tech Stack

- **Backend:** Java, Spring Boot, Spring Security, Spring Data JPA, Hibernate, Bean Validation, Flyway
- **Authentication:** Stateless JWT (`Authorization: Bearer <token>`) with BCrypt password hashing
- **Database:** MySQL 8.0 (`DECIMAL(19,2)` for all monetary fields)
- **Frontend:** React, Vite, React Router, HTML5, CSS3, JavaScript (ES6+)
- **Build & Version Control:** Maven, npm, Git & GitHub

## Prerequisites

1. **Java JDK** (Java 21 LTS recommended; Spring Boot 4.x also supports newer JDKs)
2. **Maven** (or the included `backend/mvnw.cmd` Maven Wrapper)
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

Then copy `backend/.env.example` (or set system environment variables) for:
- `DB_URL` (e.g., `jdbc:mysql://localhost:3306/fintra_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC`)
- `DB_USERNAME`
- `DB_PASSWORD`
- `JWT_SECRET` (at least 32+ random characters / 256-bit secret)
