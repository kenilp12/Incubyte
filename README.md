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
3. Schema migrations are managed automatically by Flyway on startup via `backend/src/main/resources/db/migration/V1__init_schema.sql`, `V2__align_assessment_schema.sql`, and `V3__enforce_user_role_constraint.sql`, and Hibernate validates the schema (`spring.jpa.hibernate.ddl-auto: validate`).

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
- **Initial Admin Creation (No Hardcoded Credentials):** Set `ADMIN_EMAIL` and `ADMIN_PASSWORD` (and optionally `ADMIN_NAME`) in `.env` or process environment variables before startup. `DataInitializer` hashes `ADMIN_PASSWORD` with BCrypt, creates the `ADMIN` account only if no account with that email exists, and never promotes an existing public `USER` account.
- With `SEED_ENABLED=true` (default), `DataInitializer` seeds **3 sample upcoming events** when the `events` table is empty.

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
| `POST` | `/api/bookings/{id}/cancel` | Owner only | Cancel an upcoming confirmed booking and restore seats (also accepts `PATCH`) |
| `GET` | `/api/bookings` | `ADMIN` | View all bookings (optional `?eventId=`) |

---

## 8. Screenshots

> *Pending manual capture:* Restart the backend and frontend locally and add screenshots under `docs/screenshots/` for:
> - Events Dashboard & Search Filters
> - Event Details & Ticket Booking Modal
> - My Bookings & Cancellation View
> - Admin Dashboard (Create/Edit Event, Add Seats, All Bookings)

---

## My AI Usage

- **AI Tools Identified from Development History:**
  - **Google Antigravity** — Primary AI coding assistant used throughout planning, backend TDD, database migration setup, frontend development, and business-rule auditing. Sanitized, unedited session exports in their original `.jsonl` format are stored in [`prompts/antigravity/`](prompts/antigravity/).
  - **ChatGPT** — Not evidenced in the recorded Git history or exported workspace logs at this stage. The [`prompts/chatgpt/`](prompts/chatgpt/) directory is initialized (via `.gitkeep`) to store exported ChatGPT conversations manually if ChatGPT was used outside this workspace; no conversations have been fabricated or reconstructed.
- **Co-Author Attribution:** AI-assisted commits include `Co-authored-by: Google Antigravity <noreply@google.com>` (using a non-mapping Google noreply placeholder rather than `antigravity@google.com`, which maps to an unrelated personal GitHub account), alongside the session exports in [`prompts/antigravity/`](prompts/antigravity/).
- **How AI Was Used:**
  - **Architecture & Milestone Planning:** Designing the layered `Controller → Service → Repository → Entity → DTO` backend and incremental milestone breakdown.
  - **Build & Database Troubleshooting:** Resolving `mvn spring-boot:run` plugin resolution and configuring Flyway (`flyway-core` + `flyway-database-postgresql`) alongside `V1__init_schema.sql` and `V2__align_assessment_schema.sql`.
  - **TDD Implementation & Business-Rule Audit:** Driving Red-Green-Refactor cycles across authentication/JWT, upcoming event search/filtering, concurrency-safe bookings (`PESSIMISTIC_WRITE`), owner-only cancellation and seat restoration, admin seat management, injectable `Clock` time checks, whole-number ticket validation (`accept-float-as-int: false`), and database constraint error handling.
  - **Frontend Integration:** Building and wiring the React, Vite, Tailwind CSS v4, and Axios pages and forms.
- **How Generated Code Was Reviewed and Tested:**
  - Inspected every generated entity, DTO, service method, controller endpoint, migration script, and test assertion against the Incubyte assessment requirements and business rules before accepting changes.
  - Verified **RED → GREEN → REFACTOR** behavior with JUnit 5, Mockito, `@WebMvcTest`, `@DataJpaTest`, and `@SpringBootTest` (`MockMvc`) integration suites (`cd backend && mvn clean verify` — 107 tests passing, 0 failures), verified live PostgreSQL schema validation and Tomcat startup (`mvn spring-boot:run`), built the React bundle (`cd frontend && npm run build`), and walked through UI flows in the browser.
  - Scanned and redacted sensitive `.env` credentials (`DB_PASSWORD`, `JWT_SECRET`) and captured JWT strings from exported histories in [`prompts/antigravity/`](prompts/antigravity/) while keeping the substantive transcripts intact.
