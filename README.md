# EventPass — Event Ticket Booking System

A full-stack Event Ticket Booking System built for the Incubyte Software Craftsperson Apprentice assessment using **Java 21**, **Spring Boot 3**, **PostgreSQL**, **Flyway**, and **React + Vite + Tailwind CSS**.

---

## 1. Project Overview

EventPass enables attendees to discover upcoming events, search and filter by name, venue, category, date range, and price range, book tickets with concurrency-safe seat locking, view booking history, and cancel eligible bookings. Administrators can create, edit, and delete events, expand event capacity (`add-seats`), and inspect all bookings.

---

## 2. Technology Stack

- **Backend:** Java 21 (bytecode target), Spring Boot 3.4.5, Spring Web, Spring Data JPA, Spring Security, Bean Validation, JWT (`jjwt` 0.12.6), Flyway (`flyway-core` + `flyway-database-postgresql`)
- **Database:** PostgreSQL (`ticket_booking`), H2 (PostgreSQL compatibility mode) for automated tests
- **Frontend:** React 19, Vite 6, JavaScript, Tailwind CSS v4, Axios, React Router v7
- **Testing & Build:** JUnit 5, Mockito, Spring Boot Test (`MockMvc`, `@DataJpaTest`, `@WebMvcTest`, `@SpringBootTest`), Maven 3.9+, npm

---

## 3. Architecture

- **Layered Backend Architecture:** `Controller → Service → Repository → Entity` with separate Request/Response `DTO` records and centralized exception handling in `GlobalExceptionHandler`.
- **Domain Entities (3 core tables):**
  - `User` (`users`): `id`, `name`, `email` (unique), `password` (BCrypt hash), `role` (`USER` | `ADMIN`)
  - `Event` (`events`): `id`, `eventCode` (unique), `name`, `venue`, `category`, `eventDateTime`, `ticketPrice`, `totalSeats`, `availableSeats`
  - `Booking` (`bookings`): `id`, `user`, `event`, `numberOfTickets`, `totalPrice`, `bookingDateTime`, `status` (`CONFIRMED` | `CANCELLED`)
- **Concurrency Control:** `EventRepository.findByIdForUpdate` acquires a `PESSIMISTIC_WRITE` row lock (`SELECT ... FOR UPDATE`) inside `@Transactional` booking, cancellation, and seat-expansion operations to prevent seat overselling.
- **Security:** Stateless JWT authentication via `JwtAuthenticationFilter` and `SecurityConfig`, BCrypt password hashing, and role-based access control (`USER` vs `ADMIN`).

---

## 4. Database Setup (PostgreSQL + Flyway)

1. Ensure PostgreSQL is running on `localhost:5432`.
2. Create a clean `ticket_booking` database:
   ```sql
   CREATE DATABASE ticket_booking;
   ```
3. Schema migrations are managed automatically by Flyway on startup via `backend/src/main/resources/db/migration/V1__init_schema.sql`, and Hibernate validates the schema (`spring.jpa.hibernate.ddl-auto: validate`).

---

## 5. Backend Setup

Configure environment variables (see `.env.example` for reference; do **not** commit real passwords):

```powershell
cd backend
$env:DB_URL = "jdbc:postgresql://localhost:5432/ticket_booking"
$env:DB_USERNAME = "postgres"
$env:DB_PASSWORD = "<your_postgres_password>"
mvn clean verify
mvn spring-boot:run
```

- Backend starts at `http://localhost:8080`.
- With `SEED_ENABLED=true` (default), `DataInitializer` seeds:
  - **Admin account:** `admin@eventpass.com` / `Admin@123`
  - **3 sample upcoming events** (when `events` is empty)

---

## 6. Frontend Setup

```powershell
cd frontend
npm install
npm run dev
```

- Frontend runs at `http://localhost:5173` and connects to `http://localhost:8080/api` (configurable via `VITE_API_BASE_URL`).
- To create a production build:
  ```powershell
  npm run build
  ```

---

## 7. API Endpoints

### Authentication
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register` | Public | Register a `USER` account and return JWT |
| `POST` | `/api/auth/login` | Public | Authenticate credentials and return JWT |
| `GET` | `/api/auth/me` | Authenticated | Get current authenticated user profile |

### Events
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/events` | Public / Authenticated | List upcoming events (`?search=&page=0&size=10`) |
| `GET` | `/api/events/search` | Public / Authenticated | Filter upcoming events (`name`, `venue`, `category`, `startDate`, `endDate`, `minPrice`, `maxPrice`) |
| `GET` | `/api/events/{id}` | Public / Authenticated | Get single event details |
| `POST` | `/api/events` | `ADMIN` | Create a new event |
| `PUT` | `/api/events/{id}` | `ADMIN` | Update an existing event |
| `POST` | `/api/events/{id}/add-seats` | `ADMIN` | Increase `totalSeats` and `availableSeats` (`{"seats": 50}`) |
| `DELETE` | `/api/events/{id}` | `ADMIN` | Delete an event (blocked if confirmed bookings exist) |

### Bookings
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/events/{id}/book` | Authenticated | Book tickets for an event (`{"tickets": 2}`) |
| `POST` | `/api/bookings` | Authenticated | Alternate booking endpoint (`{"eventId": 1, "numberOfTickets": 2}`) |
| `GET` | `/api/bookings/me` | Authenticated | View current user's booking history (alias: `/api/bookings/my`) |
| `GET` | `/api/bookings/{id}` | Owner or `ADMIN` | View a single booking |
| `POST` | `/api/bookings/{id}/cancel` | Owner or `ADMIN` | Cancel an upcoming confirmed booking and restore seats (also accepts `PATCH`) |
| `GET` | `/api/bookings` | `ADMIN` | View all bookings (optional `?eventId=`) |

---

## 8. Screenshots

> *Pending manual capture:* Restart the backend and frontend locally and add screenshots under `docs/screenshots/` for:
> - Events Dashboard & Search Filters
> - Event Details & Ticket Booking Modal
> - My Bookings & Cancellation View
> - Admin Dashboard (Create/Edit Event, Add Seats, All Bookings)

---

## 9. My AI Usage

- **AI Assistant Used:** Antigravity (Google DeepMind)
- **How AI Was Used:**
  - Architecture planning, milestone breakdown, and database/API contract design.
  - Implementing backend layers using TDD (writing JUnit 5 / Mockito / MockMvc / integration tests first, verifying failures, and implementing fixes for upcoming-event filtering, `GET /api/events/search`, `POST /api/events/{id}/book`, `GET /api/bookings/me`, `POST /api/bookings/{id}/cancel`, and `POST /api/events/{id}/add-seats`).
  - Diagnosing the Maven root-vs-`backend/` plugin prefix error (`NoPluginFoundForPrefixException`) and adding Flyway (`flyway-core` + `flyway-database-postgresql`) with `V1__init_schema.sql`.
  - Building and refining React + Vite + Tailwind CSS + Axios frontend pages and validation.
- **Verification & Ownership:** All code was reviewed, compiled, and verified locally via `mvn clean verify` and `npm run build`. Complete, unedited AI chat logs are exported in the [`prompts/`](prompts/) directory.
