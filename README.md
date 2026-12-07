# MediCare — Hospital Appointment Management System

A full-stack enterprise web application built with **Spring Boot 3.4 (Java 17)**, **Spring Security**,
**Spring Data JPA / Hibernate** and a responsive single-page frontend (HTML, CSS, vanilla JavaScript).

Patients book doctor appointments in real-time slots, doctors manage their daily schedule and write
consultation notes, and administrators manage departments, doctors and view hospital analytics.

---

## 1. How to run

### Requirements
* **JDK 17 or newer** (`java -version`)
* **Maven 3.8+** — or just use IntelliJ IDEA / Eclipse / VS Code, which have Maven built in
* Internet connection the first time (Maven downloads the dependencies)

### Option A — IntelliJ IDEA (easiest)
1. Unzip the project → **File ▸ Open** → select the `medicare-hms` folder (the one with `pom.xml`).
2. Wait for Maven to finish importing (progress bar at the bottom).
3. Open `src/main/java/com/medicare/MediCareApplication.java` → click the green ▶ Run button.
4. Open **http://localhost:8080** in your browser.

### Option B — Command line
```bash
cd medicare-hms
mvn spring-boot:run
```
Then open **http://localhost:8080**.

To build a runnable jar: `mvn clean package` → `java -jar target/medicare-hms-1.0.0.jar`

To run the tests: `mvn test`

### Demo accounts (created automatically on first start)
| Role    | Email                        | Password     |
|---------|------------------------------|--------------|
| Admin   | admin@medicare.com           | admin123     |
| Doctor  | priya.sharma@medicare.com    | doctor123    |
| Patient | patient@medicare.com         | patient123   |

All seeded doctors (`arjun.rao@`, `kavya.iyer@`, `rahul.menon@`, `sneha.kulkarni@` …`medicare.com`)
use the password `doctor123`. The login page also has one-click demo buttons.

> The default database is an **H2 file database** stored in `./data/` — nothing to install, and data
> survives restarts. Delete the `data` folder to reset to fresh demo data.

### Using MySQL instead (optional)
1. Start MySQL and update username/password in `src/main/resources/application-mysql.properties`.
2. Run with the `mysql` profile:
   ```bash
   mvn spring-boot:run -Dspring-boot.run.profiles=mysql
   ```
   (In IntelliJ: Run ▸ Edit Configurations ▸ Active profiles = `mysql`.)
   The database `medicare_db` and all tables are created automatically.

---

## 2. Features

**Patient**
* Self-registration and secure login
* Browse doctors filtered by department (fee, experience, working hours, bio)
* Book appointments by picking a date and a **live list of free slots**
* View upcoming / past appointments, read the doctor's notes, cancel upcoming bookings

**Doctor**
* Dashboard: today's patients, upcoming visits, bookings awaiting confirmation
* Confirm, complete (with consultation notes / prescription) or cancel appointments
* Filter schedule by status and date

**Administrator**
* Analytics dashboard: patients, doctors, departments, appointments by status and by department
* Department management (create / edit / delete, with integrity checks)
* Doctor management: create doctor login accounts, edit schedules and fees, activate / deactivate
* View and manage every appointment with filters (status, date, doctor)

---

## 3. Architecture

Classic **layered (n-tier) architecture**:

```
Browser (SPA: index.html + app.js)
        │  JSON over HTTP (session cookie)
        ▼
Controller layer   →  REST endpoints, request validation (@Valid), role checks (@PreAuthorize)
        ▼
Service layer      →  business rules, transactions (@Transactional), entity → DTO mapping
        ▼
Repository layer   →  Spring Data JPA interfaces (derived queries, JPQL, entity graphs)
        ▼
Database           →  H2 (default) / MySQL via Hibernate ORM
```

```
src/main/java/com/medicare
├── MediCareApplication.java      # entry point
├── config/        SecurityConfig, DataSeeder
├── controller/    AuthController, DepartmentController, DoctorController,
│                  AppointmentController, AdminController
├── dto/           request/response records (entities are never exposed directly)
├── entity/        AppUser, Department, Doctor, Appointment, Role, AppointmentStatus
├── exception/     GlobalExceptionHandler, ApiError, BusinessException, ResourceNotFoundException
├── repository/    Spring Data JPA repositories
└── service/       AuthService, DoctorService, AppointmentService, DepartmentService,
                   DashboardService, CustomUserDetailsService, CurrentUserService, DtoMapper
src/main/resources
├── application.properties        # H2 config
├── application-mysql.properties  # MySQL profile
└── static/                       # frontend (index.html, css/style.css, js/app.js)
src/test/java/com/medicare         # integration tests (service rules + security)
```

### Enterprise concepts demonstrated
| Concept | Where |
|---|---|
| Dependency Injection (constructor injection) | every service / controller |
| ORM & entity relationships (1-1, many-1) | `entity/` |
| Repository pattern, derived queries, JPQL, `@EntityGraph` (avoids N+1) | `repository/` |
| Declarative transactions | `@Transactional` in services |
| DTO pattern & mapping | `dto/`, `DtoMapper` |
| Bean Validation | `@NotBlank`, `@Email`, `@Size`, `@FutureOrPresent` … on DTOs |
| Centralised exception handling | `GlobalExceptionHandler` → consistent JSON errors |
| Authentication (BCrypt, sessions) & role-based authorization | `SecurityConfig`, `@PreAuthorize` |
| Profiles / externalised configuration | `application.properties`, `application-mysql.properties` |
| Automated testing (Spring Boot Test, MockMvc) | `src/test` |

---

## 4. Database design (ER)

```mermaid
erDiagram
    USERS ||--o| DOCTORS : "has profile (role = DOCTOR)"
    DEPARTMENTS ||--o{ DOCTORS : employs
    USERS ||--o{ APPOINTMENTS : "books (patient)"
    DOCTORS ||--o{ APPOINTMENTS : attends

    USERS { bigint id PK
            varchar full_name
            varchar email UK
            varchar password "BCrypt hash"
            varchar phone
            varchar role "ADMIN / DOCTOR / PATIENT"
            timestamp created_at }
    DEPARTMENTS { bigint id PK
            varchar name UK
            varchar description }
    DOCTORS { bigint id PK
            bigint user_id FK
            bigint department_id FK
            varchar specialization
            int experience_years
            decimal consultation_fee
            time available_from
            time available_to
            int slot_minutes
            boolean active }
    APPOINTMENTS { bigint id PK
            bigint patient_id FK
            bigint doctor_id FK
            date appointment_date
            time appointment_time
            varchar reason
            varchar status "BOOKED / CONFIRMED / COMPLETED / CANCELLED"
            varchar doctor_notes
            timestamp created_at }
```

---

## 5. Business rules

* A slot is free only if no **non-cancelled** appointment exists for that doctor, date and time.
* Bookings must be on a valid slot start time within the doctor's working hours.
* No bookings in the past, on **Sundays** (OPD closed) or more than **60 days** ahead.
* A patient cannot hold two appointments at the same date and time.
* Inactive doctors cannot be booked; doctors are deactivated rather than deleted to preserve history.
* A department with doctors cannot be deleted.
* Status workflow: `BOOKED → CONFIRMED → COMPLETED`, and `BOOKED/CONFIRMED → CANCELLED`.
  `COMPLETED` and `CANCELLED` are final.
* Patients may only see / cancel their own appointments; doctors only their own patients' appointments.

---

## 6. REST API

| Method | Endpoint | Access | Description |
|---|---|---|---|
| POST | `/api/auth/register` | Public | Register a patient |
| POST | `/api/auth/login` | Public | Log in (creates session) |
| POST | `/api/auth/logout` | Logged in | Log out |
| GET | `/api/auth/me` | Logged in | Current user |
| GET | `/api/departments` | Public | List departments |
| POST / PUT / DELETE | `/api/departments[/{id}]` | Admin | Manage departments |
| GET | `/api/doctors?departmentId=` | Public | Active doctors |
| GET | `/api/doctors/{id}/slots?date=YYYY-MM-DD` | Public | Free slots for a date |
| POST / PUT | `/api/doctors[/{id}]` | Admin | Create / update doctor (+ login account) |
| PATCH | `/api/doctors/{id}/toggle-active` | Admin | Activate / deactivate |
| POST | `/api/appointments` | Patient | Book an appointment |
| GET | `/api/appointments/my` | Logged in | Own appointments (patient / doctor) |
| GET | `/api/appointments/{id}` | Owner / Admin | Appointment details |
| PATCH | `/api/appointments/{id}/cancel` | Owner / Admin | Cancel |
| PATCH | `/api/appointments/{id}/status` | Doctor / Admin | Change status + notes |
| GET | `/api/admin/stats` | Admin | Dashboard statistics |
| GET | `/api/admin/doctors` | Admin | All doctors incl. inactive |
| GET | `/api/admin/appointments?status=&date=&doctorId=` | Admin | Search appointments |

Example (curl):
```bash
curl -c cookies.txt -H "Content-Type: application/json" \
     -d '{"email":"patient@medicare.com","password":"patient123"}' http://localhost:8080/api/auth/login
curl -b cookies.txt http://localhost:8080/api/appointments/my
```

Errors always come back in one format:
```json
{ "timestamp": "...", "status": 409, "error": "Conflict",
  "message": "This slot was just booked by someone else. Please pick another.",
  "path": "/api/appointments", "fieldErrors": null }
```

---

## 7. Troubleshooting

* **"Cannot resolve org.springframework:spring-aop" (or any "Cannot resolve …") / `NoClassDefFoundError`**
  → a Maven download was interrupted and Maven cached the failure. Close IntelliJ, double-click
  **`fix-maven.bat`** (Windows) or run `./fix-maven.sh`, reopen the project and click
  **Maven panel ▸ Reload All Maven Projects**. Make sure you are online (college Wi-Fi proxies can block
  `repo.maven.apache.org` — try a mobile hotspot if downloads keep failing).
* **Open the right folder**: open the `medicare-hms` folder that contains `pom.xml`, not its parent.

* **Port 8080 already in use** → change `server.port` in `application.properties`.
* **"release version 17 not supported"** → your IDE/Maven is using an older JDK; select JDK 17+.
* **Want fresh demo data** → stop the app and delete the `data/` folder.
