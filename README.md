# Event Ticket Booking System (`EventPass`)

A full-stack Event Ticket Booking System built for the Incubyte Software Craftsperson Apprentice assessment using Java 21, Spring Boot 3, PostgreSQL, and React + Vite + Tailwind CSS.

## Tech Stack

- **Backend:** Java 21, Spring Boot 3, Spring Data JPA, Spring Security, JWT (`jjwt`)
- **Database:** PostgreSQL (H2 in PostgreSQL compatibility mode for isolated tests)
- **Frontend:** React, Vite, JavaScript, Tailwind CSS, Axios
- **Testing:** JUnit 5, Mockito, Spring Boot Test (`MockMvc`, `@DataJpaTest`, `@WebMvcTest`)

## Architecture & Domain Model

- **Layered Architecture:** `Controller → Service → Repository → Entity` with separate Request/Response `DTO`s and a centralized `GlobalExceptionHandler`.
- **Entities:** Strictly 3 domain entities — `User`, `Event`, and `Booking`.
- **Concurrency Safety:** `EventRepository.findByIdForUpdate` uses a pessimistic write lock (`SELECT ... FOR UPDATE`) combined with `@Version` optimistic locking inside `@Transactional` booking/cancellation methods to prevent seat overselling.

## Running Locally

### 1. Database Setup (PostgreSQL)
Create a PostgreSQL database named `ticket_booking`:
```sql
CREATE DATABASE ticket_booking;
```

Default settings in `backend/src/main/resources/application.yml` can be overridden with environment variables (see [`.env.example`](.env.example)):
- `DB_URL` (default: `jdbc:postgresql://localhost:5432/ticket_booking`)
- `DB_USERNAME` (default: `postgres`)
- `DB_PASSWORD` (default: `postgres`)
- `JWT_SECRET` (Base64-encoded 256-bit key)
- `SEED_ENABLED` (default: `true`)

### 2. Run Backend & Tests
```bash
cd backend
mvn test
mvn spring-boot:run
```

When `SEED_ENABLED=true` (default in dev), `DataInitializer` seeds:
- **Admin account:** `admin@eventpass.com` / `Admin@123`
- **3 sample upcoming events** (if the `events` table is empty)

### 3. Run Frontend
```bash
cd frontend
npm install
npm run dev
```

Frontend runs on `http://localhost:5173` and calls `http://localhost:8080/api` (override with `VITE_API_BASE_URL`).

### 4. Production Frontend Build
```bash
cd frontend
npm run build
```
