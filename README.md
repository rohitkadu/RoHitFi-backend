<div align="center">

# 🏦 RoHitFi — Digital Banking Core API (Backend)

**Enterprise-grade Modular Monolith BFSI Banking Backend built with Spring Boot 3, Java 17, PostgreSQL (Neon), MongoDB Atlas, JWT Security, and Flyway.**

[![Live API](https://img.shields.io/badge/Live%20API-Render-46E3B7?style=for-the-badge&logo=render&logoColor=white)](https://rohitfi-backend.onrender.com/)
[![Frontend App](https://img.shields.io/badge/Live%20App-Vercel-000000?style=for-the-badge&logo=vercel&logoColor=white)](https://rohitfi.vercel.app/)
[![Swagger Docs](https://img.shields.io/badge/API%20Docs-Swagger%20UI-85EA2D?style=for-the-badge&logo=swagger&logoColor=black)](https://rohitfi-backend.onrender.com/swagger-ui.html)
[![Health Check](https://img.shields.io/badge/Status-Health%20API-22C55E?style=for-the-badge&logo=spring&logoColor=white)](https://rohitfi-backend.onrender.com/api/health)

<br/>

![Java](https://img.shields.io/badge/Java-17-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.4-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![Spring Security](https://img.shields.io/badge/Spring%20Security-JWT%20%2B%20RBAC-6DB33F?style=flat-square&logo=springsecurity&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Neon%20Cloud-4169E1?style=flat-square&logo=postgresql&logoColor=white)
![MongoDB](https://img.shields.io/badge/MongoDB-Atlas-47A248?style=flat-square&logo=mongodb&logoColor=white)
![Flyway](https://img.shields.io/badge/Flyway-Migrations-CC0200?style=flat-square&logo=flyway&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Multi--Stage-2496ED?style=flat-square&logo=docker&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-3.9-C71A36?style=flat-square&logo=apachemaven&logoColor=white)
![Bucket4j](https://img.shields.io/badge/Bucket4j-Rate%20Limiting-0EA5E9?style=flat-square)
![OpenAPI](https://img.shields.io/badge/OpenAPI-Springdoc%202.6-85EA2D?style=flat-square&logo=openapiinitiative&logoColor=black)

</div>

---

## 📌 Overview

**RoHitFi Backend** is the core REST API for **RoHitFi**, a full-stack digital banking (BFSI) platform engineered as a **Modular Monolith** with **polyglot persistence**. It separates transactional financial ledgers into **PostgreSQL (Neon)** for strict ACID compliance and relational integrity, while storing flexible KYC compliance documents and append-only system audit logs in **MongoDB Atlas**.

> **Live Deployments**
> - **Backend API:** [https://rohitfi-backend.onrender.com/](https://rohitfi-backend.onrender.com/)
> - **Swagger UI:** [https://rohitfi-backend.onrender.com/swagger-ui.html](https://rohitfi-backend.onrender.com/swagger-ui.html)
> - **OpenAPI Spec:** [https://rohitfi-backend.onrender.com/v3/api-docs](https://rohitfi-backend.onrender.com/v3/api-docs)
> - **Health Check:** [https://rohitfi-backend.onrender.com/api/health](https://rohitfi-backend.onrender.com/api/health)
> - **Keep-Alive Ping:** [https://rohitfi-backend.onrender.com/ping](https://rohitfi-backend.onrender.com/ping)
> - **Frontend App:** [https://rohitfi.vercel.app/](https://rohitfi.vercel.app/)

---

## ✨ Key Features

- **🔐 Authentication & Authorization:** Stateless JWT authentication (`jjwt 0.12.5`), BCrypt password hashing, and Role-Based Access Control (`ROLE_CUSTOMER`, `ROLE_MANAGER`).
- **👤 Customer Profile & Onboarding:** Profile management with personal details, PAN, Aadhaar last-4 masking, and address storage.
- **🪪 KYC Compliance Workflow:** Customers submit KYC documents stored in MongoDB Atlas; managers review the pending queue and approve or reject submissions with remarks and email notifications.
- **💳 Bank Accounts:** Open savings/current accounts (enforced after `VERIFIED` KYC), auto-generated unique 12-digit account numbers and IFSC codes (`ROHT000xxxx`).
- **💸 Fund Transfers & Ledger:** ACID `@Transactional` debit/credit transfers between accounts, atomic balance updates, full account statement history, and **Idempotency-Key** protection against duplicate charges.
- **💳 Virtual Debit & Credit Cards:** Issue cards with BCrypt-hashed card numbers, masked display (`XXXX-XXXX-XXXX-1234`), credit limit assignment, and instant active/blocked toggle.
- **🏠 Loans & Automated EMI Batch Engine:** Apply for Home, Vehicle, Education, or Personal loans with rule-based interest rates and EMI calculation. Managers can queue, approve, reject, or disburse loans (generating full EMI schedules). Overnight `@Scheduled` batch job (`0 0 1 * * *`) auto-deducts due EMIs using `Propagation.REQUIRES_NEW` isolation and supports manual triggering.
- **📈 Investments (Stocks & Mutual Funds):** Seeded market catalog (stocks & mutual funds), buy/sell execution debited/credited directly against bank accounts, order tracking, and live portfolio P&L summary.
- **👔 Manager Operations Console:** Dedicated `/api/manager/**` APIs for dashboard statistics, pending KYC review, loan approval/disbursement queue, and on-demand EMI batch execution.
- **📧 Async Email Notifications:** Non-blocking `@Async` transactional emails powered by **Brevo** (welcome on registration, transfer receipts, KYC & loan decision emails, loan disbursement, and investment trade receipts).
- **🛡️ Rate Limiting & Observability:** Per-IP token bucket rate limiting via **Bucket4j** (120 requests/minute), clean one-line HTTP request logging (`RequestLoggingFilter`), structured `@Slf4j` business logs, and **Spring Boot Actuator** (`/actuator/health`, `/actuator/metrics`, `/actuator/info`).
- **🗃️ Versioned Schema Migrations:** **Flyway** migrations for PostgreSQL (`V1`–`V3`).

---

## 🏗️ Architecture

```mermaid
flowchart LR
    Client["RoHitFi Frontend<br/>(React + Vite on Vercel)"]
    API["Spring Boot 3.3.4<br/>Modular Monolith (Render)"]
    PG[("Neon PostgreSQL<br/>(ACID Ledger + Flyway)")]
    Mongo[("MongoDB Atlas<br/>(KYC Docs & Audit Logs)")]
    Brevo["Brevo Email API<br/>(@Async Notifications)"]

    Client -- "HTTPS + JWT Bearer<br/>+ Idempotency-Key" --> API
    API -- "Spring Data JPA" --> PG
    API -- "Spring Data MongoDB" --> Mongo
    API -- "Async HTTP/SMTP" --> Brevo
```

### Why Modular Monolith?
- **No distributed transaction overhead** (no 2PC/Saga complexity for core ledger debits and credits).
- **Zero inter-service latency** with clean domain boundaries (`auth`, `customer`, `kyc`, `account`, `transaction`, `card`, `loan`, `investment`, `manager`, `notification`, `audit`).
- **Microservice-ready** packaging for future extraction if scale requires it.

---

## 🛠️ Technology Stack

| Category | Technology | Purpose |
| :--- | :--- | :--- |
| **Language** | ![Java](https://img.shields.io/badge/Java_17-ED8B00?style=flat-square&logo=openjdk&logoColor=white) | Core runtime |
| **Framework** | ![Spring Boot](https://img.shields.io/badge/Spring_Boot_3.3.4-6DB33F?style=flat-square&logo=springboot&logoColor=white) | Web MVC, Validation, Actuator, Mail, Scheduling |
| **Security** | ![Spring Security](https://img.shields.io/badge/Spring_Security-6DB33F?style=flat-square&logo=springsecurity&logoColor=white) ![JWT](https://img.shields.io/badge/JWT-0.12.5-000000?style=flat-square&logo=jsonwebtokens&logoColor=white) | Stateless auth, BCrypt, RBAC |
| **SQL Database** | ![PostgreSQL](https://img.shields.io/badge/PostgreSQL_(Neon)-4169E1?style=flat-square&logo=postgresql&logoColor=white) | Accounts, transactions, cards, loans, EMIs, investments, idempotency keys |
| **NoSQL Database** | ![MongoDB](https://img.shields.io/badge/MongoDB_Atlas-47A248?style=flat-square&logo=mongodb&logoColor=white) | KYC documents & immutable audit logs |
| **DB Migrations** | ![Flyway](https://img.shields.io/badge/Flyway-CC0200?style=flat-square&logo=flyway&logoColor=white) | Versioned PostgreSQL migrations (`V1`–`V3`) |
| **Rate Limiting** | ![Bucket4j](https://img.shields.io/badge/Bucket4j_8.10.1-0EA5E9?style=flat-square) | Token bucket rate limiter (120 req/min/IP) |
| **API Docs** | ![Swagger](https://img.shields.io/badge/Springdoc_OpenAPI_2.6-85EA2D?style=flat-square&logo=swagger&logoColor=black) | Interactive Swagger UI & OpenAPI JSON |
| **Email** | ![Brevo](https://img.shields.io/badge/Brevo_API-0B996E?style=flat-square) | Async transactional email notifications |
| **Build & Container** | ![Maven](https://img.shields.io/badge/Maven-C71A36?style=flat-square&logo=apachemaven&logoColor=white) ![Docker](https://img.shields.io/badge/Docker-2496ED?style=flat-square&logo=docker&logoColor=white) | Multi-stage Docker build on Eclipse Temurin 17 |
| **Hosting** | ![Render](https://img.shields.io/badge/Render-46E3B7?style=flat-square&logo=render&logoColor=white) | Production cloud deployment |

---

## 🔐 Authentication & Security Model

1. **JWT Flow:**
   - Register (`POST /api/auth/register`) or Login (`POST /api/auth/login`) returns a signed JWT containing the user's `mobile`, `role`, and `userId`.
   - Default expiration: `86400000 ms` (24 hours).
   - Clients send `Authorization: Bearer <token>` on every protected request.
2. **Filter Chain (`SecurityConfig`):**
   - `JwtAuthFilter` validates signatures and expiration, populating `SecurityContextHolder`. Invalid tokens return `401 Unauthorized` with `WWW-Authenticate: Bearer error="invalid_token"`.
   - `RequestLoggingFilter` runs immediately after `JwtAuthFilter` and logs a single clean line per API request:
     ```text
     POST /api/transactions/transfer | user=9876543210 (ROLE_CUSTOMER) | status=200 | 145ms
     ```
     (Skips `OPTIONS`, `/actuator/**`, `/swagger-ui/**`, and `/v3/api-docs/**`.)
3. **Access Rules:**
   - **Public:** `/`, `/ping`, `/api/health`, `/api/auth/**`, `/swagger-ui/**`, `/v3/api-docs/**`, `/actuator/**`
   - **Manager Only (`ROLE_MANAGER`):** `/api/manager/**`
   - **Authenticated (Any Role):** All other `/api/**` routes
4. **Defense in Depth:**
   - **CSRF disabled** (stateless JWT API).
   - **CORS** configured with `allowedOriginPatterns("*")`, credentials enabled, and `Idempotency-Key` explicitly allowed.
   - **Rate Limiting** via `RateLimitInterceptor` + Bucket4j: **120 requests/minute per IP** on `/api/**`.
   - **Password & Card Hashing** via `BCryptPasswordEncoder`.
   - **Idempotent Transfers** via `Idempotency-Key` header persisted in PostgreSQL `idempotency_keys`.

---

## 📡 API Endpoints Reference

### System & Health
| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/` | Public | HTML landing page |
| `GET` | `/ping` | Public | Plain-text keep-alive (`RoHitFi backend is awake.`) |
| `GET` | `/api/health` | Public | JSON service health check |
| `GET` | `/actuator/health` | Public | Spring Boot Actuator health details |
| `GET` | `/actuator/metrics/{name}` | Public | JVM & system metrics |

### Auth (`/api/auth`)
| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register` | Public | Register a new customer & send welcome email |
| `POST` | `/api/auth/login` | Public | Authenticate & receive JWT |

### Customer (`/api/customers`)
| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/customers/profile` | JWT | Create or update customer profile |
| `GET` | `/api/customers/me` | JWT | Fetch current customer profile |

### KYC (`/api/kyc` & `/api/manager/kyc`)
| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/kyc` | JWT | Submit KYC document to MongoDB |
| `GET` | `/api/kyc/me` | JWT | Get current customer's KYC status |
| `PUT` | `/api/kyc/{id}/verify` | JWT (`ROLE_MANAGER`) | Verify or reject KYC submission |
| `GET` | `/api/manager/kyc/pending` | `ROLE_MANAGER` | List pending KYC submissions |

### Accounts (`/api/accounts`)
| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/accounts` | JWT | Open a new account (requires `VERIFIED` KYC) |
| `GET` | `/api/accounts/my` | JWT | List logged-in customer's accounts |
| `GET` | `/api/accounts/{accountNo}` | JWT | Fetch account by 12-digit account number |

### Transactions (`/api/transactions`)
| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/transactions/transfer` | JWT | Fund transfer (supports `Idempotency-Key` header) |
| `GET` | `/api/transactions/{accountNo}/statement` | JWT | Fetch transaction statement |

### Cards (`/api/cards`)
| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/cards/issue` | JWT | Issue virtual Debit or Credit card |
| `GET` | `/api/cards/my` | JWT | List customer's masked cards |
| `PUT` | `/api/cards/{cardId}/toggle-block` | JWT | Block or unblock a card |

### Loans (`/api/loans` & `/api/manager/loans`)
| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/loans/apply` | JWT | Apply for a loan |
| `GET` | `/api/loans/my` | JWT | List customer's loans |
| `GET` | `/api/loans/{loanId}/schedule` | JWT | View loan EMI schedule |
| `GET` | `/api/manager/loans/queue` | `ROLE_MANAGER` | View loans pending review |
| `PUT` | `/api/manager/loans/{loanId}/approve` | `ROLE_MANAGER` | Approve a pending loan |
| `PUT` | `/api/manager/loans/{loanId}/disburse` | `ROLE_MANAGER` | Disburse loan & generate EMI schedule |
| `PUT` | `/api/manager/loans/{loanId}/reject` | `ROLE_MANAGER` | Reject a loan with remark |

### Investments (`/api/investments`)
| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/investments/stocks` | JWT | List available stocks |
| `GET` | `/api/investments/mutual-funds` | JWT | List available mutual funds |
| `POST` | `/api/investments/buy` | JWT | Buy stock or mutual fund units |
| `POST` | `/api/investments/sell` | JWT | Sell held stock or mutual fund units |
| `GET` | `/api/investments/portfolio` | JWT | Portfolio summary with P&L |

### Manager Operations (`/api/manager`)
| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/manager/dashboard/stats` | `ROLE_MANAGER` | System-wide dashboard stats |
| `POST` | `/api/manager/batch/run-emi-processing` | `ROLE_MANAGER` | Manually trigger daily EMI batch job |

---

## 🗄️ Database & Migrations

### Polyglot Persistence
- **PostgreSQL (Neon):** `users`, `customers`, `accounts`, `transactions`, `cards`, `loans`, `loan_emis`, `stocks`, `mutual_funds`, `investment_holdings`, `investment_orders`, `idempotency_keys`.
- **MongoDB Atlas:** `kyc_documents`, `audit_logs`.

### Flyway Migrations (`src/main/resources/db/migration/`)
- `V1__add_loan_manager_audit_fields.sql`
- `V2__add_loan_optimistic_lock_version.sql`
- `V3__allow_loan_and_emi_transaction_modes.sql`

> Note: `spring.jpa.hibernate.ddl-auto` is set to `none` to keep schema changes strictly controlled.

---

## 📁 Project Structure

```text
rohitfi-backend/
├── Dockerfile
├── pom.xml
├── ARCHITECTURE_REVISION.md
└── src/main/
    ├── java/com/rohitfi/
    │   ├── RohitFiApplication.java
    │   ├── config/          # SecurityConfig, JwtAuthFilter, RequestLoggingFilter, HealthController, SwaggerConfig, WebMvcConfig
    │   ├── common/          # JwtUtil, RateLimitingService, IdempotencyService, GlobalExceptionHandler, ApiError
    │   ├── auth/            # Registration & login
    │   ├── customer/        # Customer profile management
    │   ├── kyc/             # KYC submission & ManagerKycController (MongoDB)
    │   ├── account/         # Bank account creation & lookup
    │   ├── transaction/     # Transfers & account statements
    │   ├── card/            # Debit/credit card issuance & toggle
    │   ├── loan/            # Loans, ManagerLoanController & EmiBatchService
    │   ├── investment/      # Stocks, mutual funds, buy/sell & portfolio
    │   ├── manager/         # ManagerDashboardController & BatchController
    │   ├── notification/    # Async Brevo EmailService
    │   ├── audit/           # AuditLog document & repository (MongoDB)
    │   ├── payment/         # Package reserved for future module
    │   └── upi/             # Package reserved for future module
    └── resources/
        ├── application.yml
        └── db/migration/    # Flyway SQL migrations (V1–V3)
```

---

## ⚙️ Environment Variables

| Variable | Required | Default | Description |
| :--- | :---: | :--- | :--- |
| `DB_URL` | ✅ | — | Neon PostgreSQL JDBC URL (`jdbc:postgresql://...`) |
| `DB_USER` | ✅ | — | PostgreSQL username |
| `DB_PASS` | ✅ | — | PostgreSQL password |
| `MONGO_URI` | ✅ | — | MongoDB Atlas connection URI |
| `JWT_SECRET` | ✅ | — | Secret key (32+ chars) for signing JWTs |
| `PORT` | ❌ | `8080` | HTTP server port |
| `ADMIN_PASS` | ❌ | `admin123` | Spring Security basic user password |
| `BREVO_API_KEY` | ❌ | `""` | Brevo API key for transactional emails |
| `BREVO_SENDER_EMAIL` | ❌ | configured default | Verified sender email address in Brevo |

---

## 🚀 Local Setup

### Option 1: Maven
```bash
git clone https://github.com/rohitkadu/rohitfi-backend.git
cd rohitfi-backend

# Set environment variables (or create src/main/resources/application-local.yml and use -Dspring.profiles.active=local)
mvn spring-boot:run
```
Verify: `GET http://localhost:8080/api/health` → `{"status":"UP","service":"RoHitFi Backend"}`

### Option 2: Docker
```bash
docker build -t rohitfi-backend .
docker run -p 8080:8080 \
  -e DB_URL="jdbc:postgresql://..." \
  -e DB_USER="..." \
  -e DB_PASS="..." \
  -e MONGO_URI="mongodb+srv://..." \
  -e JWT_SECRET="your-32-char-secret" \
  rohitfi-backend
```

---

## 📄 License

This project is licensed under the [LICENSE](LICENSE) file in this repository.

---

<div align="center">

**Built with ☕ Java & Spring Boot — RoHitFi Digital Banking Platform**

<sub>Keywords: Spring Boot banking backend, BFSI modular monolith, Java 17 REST API, Neon PostgreSQL, MongoDB Atlas, JWT RBAC authentication, Flyway migrations, Bucket4j rate limiting, Idempotent fund transfers, Digital banking portfolio project</sub>

</div>
