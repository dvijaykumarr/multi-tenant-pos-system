# Enterprise Multi-Tenant SaaS POS System (Backend)

[![Java](https://img.shields.io/badge/Java-17-orange.svg)](https://openjdk.org/projects/jdk/17/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.2-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Spring Security](https://img.shields.io/badge/Security-Stateless%20JWT%20%2B%205--Role%20RBAC-blue.svg)](https://spring.io/projects/spring-security)
[![Tests](https://img.shields.io/badge/Tests-20%20Passing%20(JUnit%205%20%2B%20Mockito%20%2B%20H2)-success.svg)](#automated-testing)
[![Docker](https://img.shields.io/badge/Docker-Multi--Stage%20Build-2496ED.svg)](Dockerfile)
[![Live Demo](https://img.shields.io/badge/Live%20App-Vercel%20%2B%20Render%20%2B%20Railway-black.svg)](https://multi-tenant-pos-system.vercel.app)

A production-hardened, multi-tenant **Point of Sale (POS) & Retail Operations** backend built with **Spring Boot 4**, **Spring Security (JWT + RBAC)**, **Spring Data JPA / Hibernate 7**, and **MySQL** — supporting multi-store onboarding, branch management, catalog & bulk CSV inventory, deadlock-free transactional billing, idempotent refunds, cashier shift reconciliation, loyalty rewards, SaaS subscriptions, and role-scoped analytics.

---

## Live Deployment & Demo Access

| Component | Platform | Live Link / Repository |
| :--- | :--- | :--- |
| **Live Web App (Frontend)** | Vercel | [https://multi-tenant-pos-system.vercel.app](https://multi-tenant-pos-system.vercel.app) |
| **Backend REST API** | Render (Docker) | [https://multi-tenant-pos-system.onrender.com](https://multi-tenant-pos-system.onrender.com) |
| **API Docs (Swagger UI)** | Render | [https://multi-tenant-pos-system.onrender.com/swagger-ui.html](https://multi-tenant-pos-system.onrender.com/swagger-ui.html) |
| **Health Endpoint** | Render | [https://multi-tenant-pos-system.onrender.com/health](https://multi-tenant-pos-system.onrender.com/health) |
| **Database** | Railway | Managed MySQL 9.x (`railway`) |
| **Frontend Repository** | GitHub | [dvijaykumarr/pos-frontend](https://github.com/dvijaykumarr/pos-frontend) |

### 5-Role Demo Credentials (Store: **Kanaka Durga Wines**)

| Role | Email | Password | Primary Scope |
| :--- | :--- | :--- | :--- |
| **Platform Super Admin** (`ROLE_ADMIN`) | `superadmin@demo.com` | `Demo@1234` | Store moderation (`ACTIVE`/`BLOCKED` + reason), plans, platform dashboard |
| **Store Owner** (`ROLE_STORE_ADMIN`) | `owner@demo.com` | `Demo@1234` | Store setup, branches, staff, catalog, subscriptions, store analytics |
| **Store Manager** (`ROLE_STORE_MANAGER`) | `storemgr@demo.com` | `Demo@1234` | Branches, catalog, inventory, branch staff, store analytics & alerts |
| **Branch Manager** (`ROLE_BRANCH_MANAGER`) | `bm1@demo.com` | `Demo@1234` | Branch inventory & CSV import, refunds, transactions, branch analytics |
| **Cashier** (`ROLE_BRANCH_CASHIER`) | `cashier1@demo.com` | `Demo@1234` | POS terminal billing, shifts, refunds, customer lookup & loyalty points |

> *Note: Free-tier Render/Railway instances may sleep after inactivity; the initial wake-up request takes ~15–45 seconds.*

---

## Table of Contents

- [Overview & Key Engineering Highlights](#-overview--key-engineering-highlights)
- [System & Cloud Architecture](#-system--cloud-architecture)
- [Security, Authentication & Multi-Tenancy Flow](#-security-authentication--multi-tenancy-flow)
- [Transactional Checkout & Refund Concurrency Flow](#-transactional-checkout--refund-concurrency-flow)
- [Authorization & RBAC Matrix](#-authorization--rbac-matrix)
- [Database Design & ER Diagram](#-database-design--er-diagram)
- [REST API Reference (18 Controllers · 110 Endpoints)](#-rest-api-reference-18-controllers--110-endpoints)
- [Global Exception Handling & Error Contract](#-global-exception-handling--error-contract)
- [Automated Testing](#-automated-testing)
- [Tech Stack & Project Structure](#-tech-stack--project-structure)
- [Local Setup, Docker & Environment Variables](#-local-setup-docker--environment-variables)
- [Future Improvements](#-future-improvements)
- [Author](#-author)

---

## Overview & Key Engineering Highlights

| Metric | Implemented Scope |
| :--- | :--- |
| **REST Surface** | **110 endpoints** across **18 `@RestController` classes** |
| **Persistence Model** | **13 JPA `@Entity` tables** + **2 `@Embeddable` types** + **13 Spring Data JPA repositories** |
| **Architecture** | Layered Monolith (`Controller → Service → Repository`) with **DTO & Static Mapper patterns** |
| **Security & Tenancy** | Stateless HMAC-SHA JWT (`JwtValidator`) + `5`-role `@PreAuthorize(AccessRules)` + cross-store IDOR blocking (`TenantAccessService`) |
| **Data Integrity** | `@Transactional(rollbackFor = Exception.class)`, `PESSIMISTIC_WRITE` row locks, `TreeMap` deadlock ordering, server-side pricing |
| **Automated Tests** | **20 tests** (`14` JUnit 5/Mockito unit tests + `6` `@SpringBootTest` H2 `MockMvc` integration tests) |

### Core Capabilities Implemented
- **Multi-Tenant Isolation (`TenantAccessService`):** Every read, write, update, delete, and analytics query enforces store/branch ownership (`assertSameStore`, `assertSameBranch`, `assertSameStoreAdmin`, `assertCanAccessUser`), returning `403 Forbidden` on cross-tenant access attempts.
- **Authoritative Server-Side POS Checkout:** Client `totalAmount` is ignored; `OrderServiceImpl` computes line totals from DB `sellingPrice`, clamps `PERCENTAGE` (`0–100%`) and `FIXED` (`0–subtotal`) discounts, applies store-configured `taxRate` (default `18%`), deducts branch inventory atomically, and awards customer loyalty points (`floor(totalAmount / 100)`).
- **Concurrency & Deadlock Prevention:** Order checkout, order deletion, and refunds sort target `productId` keys using a deterministic **`TreeMap`** before acquiring **`PESSIMISTIC_WRITE`** locks (`findAllForUpdateByProductIdAndBranchId` / `findByIdForUpdate`), preventing race conditions, negative stock, and circular lock deadlocks.
- **Idempotent Refund Lifecycle:** Partial and full refunds lock the parent `Order`, validate refundable balance, block duplicate/cancelled/pending refunds (`409 Conflict`), transition fully refunded orders to `OrderStatus.REFUNDED`, and restore branch stock atomically.
- **Shift Register Reconciliation:** Cashiers can run multiple sequential shifts per day (`findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc`), compute net sales excluding `CANCELLED`/`REFUNDED` orders, and persist payment-method breakdowns.
- **Bulk Operations, Loyalty & SaaS Billing:** Includes transactional CSV stock upsert (`POST /api/inventories/branch/{branchId}/import`), customer loyalty point adjustments, token-expiring password reset (`/auth/forgot-password`, `/auth/reset-password`), store moderation with rejection reasons, and DB-backed `SubscriptionPlan` / `Subscription` APIs with startup seeding.

---

## System & Cloud Architecture

```mermaid
flowchart LR
    subgraph Cloud["3-Tier Free Cloud Deployment"]
        FE["React 19 + Vite + Redux Toolkit<br/>Vercel CDN + SPA Rewrites"]
        BE["Spring Boot 4.0.2 Docker API<br/>Render Web Service (512 MB RAM)"]
        DB[("Managed MySQL 9.x<br/>Railway TCP Proxy")]
        PING["cron-job.org / UptimeRobot<br/>GET /health every 10 min"]
    end

    FE -->|"HTTPS + Bearer JWT<br/>CORS Whitelisted"| BE
    BE -->|"JDBC + HikariCP + TLS"| DB
    PING -->|"Keeps container warm<br/>No DB query"| BE
```

### Internal Layered Request Flow

```mermaid
flowchart TD
    REQ["HTTP Request + Authorization: Bearer JWT"] --> CORS["CorsConfigurationSource"]
    CORS --> JWT["JwtValidator (OncePerRequestFilter)<br/>Verify HMAC signature, issuer, expiry & DB User.enabled"]
    JWT --> URL["SecurityConfig URL Rules<br/>/auth/**, /health, /error -> permitAll<br/>/api/super-admin/** -> ROLE_ADMIN<br/>/api/** -> authenticated | anyRequest -> denyAll"]
    URL --> CTRL["@RestController + @Valid / @Validated<br/>@PreAuthorize(AccessRules.*)"]
    CTRL --> SVC["Service Layer (@Transactional)<br/>TenantAccessService + Business Logic"]
    SVC --> MAP["Static Mappers & DTOs<br/>OrderMapper, StoreMapper, InventoryMapper, UserMapper"]
    SVC --> REPO["Spring Data JPA Repositories<br/>Derived + JPQL + PESSIMISTIC_WRITE"]
    REPO --> MYSQL[("MySQL / H2 (Test)")]
    CTRL -.->|"Exceptions"| ADVICE["GlobalExceptionHandler (@RestControllerAdvice)<br/>Uniform 400 / 401 / 403 / 404 / 409 JSON"]
```

---

## Security, Authentication & Multi-Tenancy Flow

```mermaid
sequenceDiagram
    autonumber
    participant C as Client (React / Postman)
    participant S as Spring Security + JwtValidator
    participant A as AuthController / AuthServiceImpl
    participant T as TenantAccessService
    participant DB as MySQL (user / store / branch)

    C->>A: POST /auth/signup (even with role=ROLE_ADMIN)
    A->>DB: Force role = ROLE_STORE_ADMIN + BCrypt password
    A-->>C: AuthResponse (JWT + UserDto)

    C->>S: Request /api/orders/{id} with Bearer JWT
    S->>S: Parse HMAC signature, issuer, expiry (JwtProvider)
    S->>DB: Load User by email & verify enabled == true
    alt Token invalid or User disabled
        S-->>C: 401 Unauthorized JSON
    else Authenticated
        S->>T: @PreAuthorize passes -> Service calls assertSameBranch / assertSameStore
        alt Caller belongs to another Store or Branch
            T-->>C: 403 Forbidden JSON (GlobalExceptionHandler)
        else Same Tenant Scope (or ROLE_ADMIN)
            T-->>C: 200 OK JSON DTO
        end
    end
```

### Implemented Security Hardening
- **Stateless Session Management:** `SessionCreationPolicy.STATELESS`, CSRF disabled for Bearer-token API, default-deny (`anyRequest().denyAll()`).
- **Live Account Revocation Check:** `JwtValidator` queries `UserRepository` on every request so deactivated employees (`enabled = false`) lose API access immediately without waiting for token expiration.
- **Privilege Escalation Prevention:** Public `POST /auth/signup` ignores any client-supplied role and assigns `ROLE_STORE_ADMIN`; `EmployeeController` / `EmployeeServiceImpl` reject attempts to create `ROLE_ADMIN` or `ROLE_STORE_ADMIN` accounts.
- **Secret Strength Guard & Externalized Secrets:** `JwtProvider` refuses startup if `jwt.secret` is shorter than 32 bytes. Production credentials (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`) are injected strictly via environment variables.

---

## Transactional Checkout & Refund Concurrency Flow

```mermaid
sequenceDiagram
    autonumber
    participant Cashier as Cashier / Branch Manager
    participant OrdSvc as OrderServiceImpl (@Transactional)
    participant RefSvc as RefundServiceImpl (@Transactional)
    participant InvRepo as InventoryRepository (PESSIMISTIC_WRITE)
    participant OrdRepo as OrderRepository

    Cashier->>OrdSvc: POST /api/orders (items, discount, paymentType, tampered totalAmount)
    OrdSvc->>OrdSvc: Sort productIds in TreeMap (prevents AB-BA deadlocks)
    loop For each productId in sorted order
        OrdSvc->>InvRepo: SELECT ... FOR UPDATE (branch_id, product_id)
        alt Stock < requestedQty
            OrdSvc-->>Cashier: 409/400 IllegalStateException (Full TX Rollback)
        else Stock sufficient
            OrdSvc->>InvRepo: Deduct quantity & save
        end
    end
    OrdSvc->>OrdSvc: Compute subtotal, clamped discount, store GST taxRate & totalAmount server-side
    OrdSvc->>OrdRepo: Save Order + OrderItems & award customer loyaltyPoints
    OrdSvc-->>Cashier: 200 OK OrderDto

    Cashier->>RefSvc: POST /api/refunds (orderId, reason, amount)
    RefSvc->>OrdRepo: findByIdForUpdate(orderId) (PESSIMISTIC_WRITE)
    alt Order already REFUNDED or CANCELLED
        RefSvc-->>Cashier: 409 ConflictException
    else Full Refundable Balance Covered
        RefSvc->>InvRepo: Lock sorted productIds & restore quantities
        RefSvc->>OrdRepo: Set status = REFUNDED & save Refund
        RefSvc-->>Cashier: 200 OK RefundDTO
    end
```

---

## Authorization & RBAC Matrix

Centralized in [`AccessRules.java`](src/main/java/com/tap/configuration/AccessRules.java) and enforced with `@EnableMethodSecurity` across protected controller endpoints:

| Constant | Role Expression |
| :--- | :--- |
| `PLATFORM_ADMIN` | `hasRole('ADMIN')` |
| `STORE_ADMIN` | `hasRole('STORE_ADMIN')` |
| `STORE_LEVEL` | `hasAnyRole('STORE_ADMIN','STORE_MANAGER')` |
| `BRANCH_LEVEL` | `hasAnyRole('STORE_ADMIN','STORE_MANAGER','BRANCH_MANAGER')` |
| `POS_OPERATOR` | `hasAnyRole('BRANCH_CASHIER','BRANCH_MANAGER')` |
| `CASHIER` | `hasRole('BRANCH_CASHIER')` |
| `ALL_STAFF` | `hasAnyRole('STORE_ADMIN','STORE_MANAGER','BRANCH_MANAGER','BRANCH_CASHIER')` |
| `ANY_USER` | `isAuthenticated()` |

<details>
<summary><strong>Expand Full Module-by-Role Permission Matrix</strong></summary>

| Module | Endpoints / Operations | Allowed Roles | Tenant Isolation Scope |
| :--- | :--- | :--- | :--- |
| **Health & Auth** | `GET /health`, `POST /auth/signup`, `login`, `forgot-password`, `reset-password` | Public | N/A |
| **Users** | `GET /api/users/profile` | Authenticated | Current caller |
| **Users** | `GET /api/users/{id}` | `ALL_STAFF` / `PLATFORM_ADMIN` | Same store / branch |
| **Stores** | `POST /api/stores`, `GET /api/stores/admin`, `DELETE /api/stores/{id}` | `STORE_ADMIN` | Owning store |
| **Stores** | `PUT /api/stores/{id}` | `STORE_ADMIN`, `PLATFORM_ADMIN` | Owner or Super Admin |
| **Stores** | `GET /api/stores`, `PUT /api/stores/{id}/moderate?status=&reason=` | `PLATFORM_ADMIN` | Platform-wide |
| **Stores** | `GET /api/stores/employee` | `ALL_STAFF` | Assigned store |
| **Branches** | `POST / PUT / DELETE / GET /api/branches/**` | `STORE_LEVEL` (`GET`: same-store/branch) | Same store |
| **Employees** | `POST /api/employees/store/{storeId}`, `PUT`, `DELETE`, `PATCH /{id}/status`, `/{id}/reset-password` | `STORE_ADMIN` | Same store |
| **Employees** | `POST /api/employees/branch/{branchId}` | `BRANCH_LEVEL` | Same store & branch |
| **Employees** | `GET /api/employees/store/{storeId}`, `GET /branch/{branchId}` | `STORE_LEVEL` / `BRANCH_LEVEL` | Same store / branch |
| **Categories & Products** | Create, update, delete | `STORE_LEVEL` | Same store |
| **Categories & Products** | List by store, search products | `ALL_STAFF` | Same store |
| **Inventory** | Create, update, delete, `POST /branch/{branchId}/import` (CSV) | `BRANCH_LEVEL` | Same branch |
| **Inventory** | Query by branch / product | `ALL_STAFF` | Same branch |
| **Customers** | Create, update, search, `PATCH /{id}/loyalty-points` | `ALL_STAFF` | Same store |
| **Customers** | List all / Delete | `BRANCH_LEVEL` / `STORE_LEVEL` | Same store |
| **Orders** | `POST /api/orders` | `POS_OPERATOR` | Assigned branch |
| **Orders** | `GET /api/orders/**` / `DELETE /api/orders/{id}` | `ALL_STAFF` / `BRANCH_LEVEL` | Same store / branch |
| **Refunds** | `POST /api/refunds` | `POS_OPERATOR` | Same branch |
| **Refunds** | List / Query / Delete | `STORE_LEVEL` / `BRANCH_LEVEL` / `ALL_STAFF` | Same store / branch |
| **Shift Reports** | `POST /start`, `PATCH /end`, `GET /current` | `CASHIER` | Current cashier |
| **Shift Reports** | Query by branch / cashier / id | `BRANCH_LEVEL` / `ALL_STAFF` | Same store / branch |
| **Subscriptions** | `GET /api/subscription-plans`, `POST /subscribe`, `POST /upgrade` | `ANY_USER` / `STORE_ADMIN` | Own store |
| **Subscriptions (Admin)** | Plans CRUD (`/api/super-admin/subscription-plans`), `/api/subscriptions/admin/**` | `PLATFORM_ADMIN` | Platform-wide |
| **Analytics** | Branch / Store / Super Admin Dashboards | `BRANCH_LEVEL` / `STORE_LEVEL` / `PLATFORM_ADMIN` | Same branch / store / platform |

</details>

---

## Database Design & ER Diagram

Schema constraints include a composite unique key `uk_inventory_branch_product` on `inventory(branch_id, product_id)`, store-linked customers (`store_id`), server-calculated order breakdown columns (`subtotal`, `tax_rate`, `tax_amount`, `discount_type`, `discount_value`, `discount_amount`, `note`), `User.enabled`, password reset token expiry fields, and store `rejection_reason`.

```mermaid
erDiagram
    STORE ||--o{ BRANCH : has
    STORE ||--o{ USER : employs
    STORE ||--o{ CATEGORY : defines
    STORE ||--o{ PRODUCT : owns
    STORE ||--o{ CUSTOMER : tracks
    STORE ||--o{ SUBSCRIPTION : subscribes
    SUBSCRIPTION_PLAN ||--o{ SUBSCRIPTION : governs
    CATEGORY ||--o{ PRODUCT : categorizes
    BRANCH ||--o{ INVENTORY : stocks
    PRODUCT ||--o{ INVENTORY : stocked_in
    BRANCH ||--o{ ORDER : processes
    USER ||--o{ ORDER : rings_up
    CUSTOMER ||--o{ ORDER : places
    ORDER ||--|{ ORDER_ITEM : contains
    PRODUCT ||--o{ ORDER_ITEM : billed_in
    ORDER ||--o{ REFUND : triggers
    BRANCH ||--o{ SHIFT_REPORT : logs
    USER ||--o{ SHIFT_REPORT : works
    SHIFT_REPORT ||--o{ REFUND : records
```

---

## REST API Reference (18 Controllers · 110 Endpoints)

Base URL (local): `http://localhost:5000` | Production: `https://multi-tenant-pos-system.onrender.com`

| Controller | Base Path | Endpoints | Key Responsibilities |
| :--- | :--- | :---: | :--- |
| `HealthController` | `/health` | 1 | Unauthenticated liveness probe (`{"status":"UP"}`) |
| `AuthController` | `/auth` | 4 | Store-admin signup, JWT login, `forgot-password`, `reset-password` |
| `UserController` | `/api/users` | 2 | Caller profile (`GET /profile`), user lookup by ID |
| `StoreController` | `/api/stores` | 8 | Store onboarding, update, delete, status moderation + reason |
| `BranchController` | `/api/branches` | 5 | Branch CRUD, working days & timings, manager assignment |
| `EmployeeController` | `/api/employees` | 7 | Store/branch staff onboarding, status toggle, password reset |
| `CategoryController` | `/api/categories` | 4 | Store-scoped category CRUD |
| `ProductController` | `/api/products` | 5 | Product CRUD (`PATCH`/`PUT`), SKU/brand/name search |
| `InventoryController` | `/api/inventories` | 7 | Branch stock CRUD + **bulk CSV import** (`/branch/{id}/import`) |
| `CustomerController` | `/api/customers` | 7 | Store-scoped customer CRUD, search, **loyalty points PATCH** |
| `OrderController` | `/api/orders` | 8 | Atomic POS checkout, branch/cashier/customer/today/recent queries |
| `RefundController` | `/api/refunds` | 8 | Locked partial/full refunds, shift/branch/cashier queries |
| `ShiftReportController` | `/api/shift-reports` | 8 | Shift start/end, live current shift progress, date & branch queries |
| `BranchAnalyticsController` | `/api/branch-analytics` | 6 | Daily sales, top products/cashiers, payment & category breakdown |
| `StoreAnalyticsController` | `/api/store/analytics/{storeAdminId}` | 11 | Monthly/daily trends, category/payment/branch insights, store alerts |
| `AdminDashboardController` | `/api/super-admin/dashboard` | 3 | Platform store counts, 7-day registrations, status distribution |
| `SubscriptionPlanController` | `/api/.../subscription-plans` | 6 | Authenticated active plan list + Super Admin plan CRUD & seeding |
| `SubscriptionController` | `/api/subscriptions` | 9 | Subscribe, upgrade, cancel, activate, expiring & admin listings |

---

## Global Exception Handling & Error Contract

All controller validation errors, domain conflicts, security denials, and missing resources are handled centrally by [`GlobalExceptionHandler.java`](src/main/java/com/tap/exceptions/GlobalExceptionHandler.java):

| HTTP Status | Trigger Examples |
| :--- | :--- |
| `400 Bad Request` | Jakarta `@Valid` DTO field violations (`fieldErrors`), malformed JSON, invalid arguments |
| `401 Unauthorized` | Missing, expired, tampered JWT, disabled user (`User.enabled == false`), bad credentials |
| `403 Forbidden` | Insufficient `@PreAuthorize` role or cross-store/cross-branch `TenantAccessService` block |
| `404 Not Found` | `ResourceNotFoundException` / `EntityNotFoundException` |
| `409 Conflict` | Duplicate email/SKU, duplicate refund, already-open shift, database unique constraint violations |

Example validation response:

```json
{
  "timestamp": "2026-12-28T14:36:57.213",
  "status": 400,
  "error": "Bad Request",
  "message": "items: Order must contain at least one item",
  "path": "/api/orders",
  "fieldErrors": {
    "items": "Order must contain at least one item"
  }
}
```

---

## Automated Testing

The backend includes **20 automated JUnit 5 tests** covering both isolated business logic (Mockito) and full Spring Boot + Spring Security + Hibernate + H2 HTTP workflows (`MockMvc`):

| Test Suite | Type | Tests | What Is Verified |
| :--- | :--- | :---: | :--- |
| [`OrderServiceImplTest`](src/test/java/com/tap/service/impl/OrderServiceImplTest.java) | Unit (Mockito) | 4 | Tamper-proof server pricing, loyalty accrual, `TreeMap` lock order (`InOrder`), stock rollback, cross-store product rejection |
| [`RefundServiceImplTest`](src/test/java/com/tap/service/impl/RefundServiceImplTest.java) | Unit (Mockito) | 3 | Full refund stock restoration, partial refund tracking, excess/duplicate `ConflictException` |
| [`TenantAccessServiceTest`](src/test/java/com/tap/service/TenantAccessServiceTest.java) | Unit (Mockito) | 3 | `ROLE_ADMIN` global access, cross-store block, cross-branch block within same store |
| [`ShiftReportServiceImplTest`](src/test/java/com/tap/service/impl/ShiftReportServiceImplTest.java) | Unit (Mockito) | 2 | Concurrent shift guard (`ConflictException`), net sales calculation excluding `CANCELLED` orders |
| [`AuthServiceImplTest`](src/test/java/com/tap/service/impl/AuthServiceImplTest.java) | Unit (Mockito) | 2 | Signup role enforcement (`ROLE_STORE_ADMIN`), reset token expiration validation |
| [`PosApiIntegrationTest`](src/test/java/com/tap/PosApiIntegrationTest.java) | Integration (`@SpringBootTest` + `MockMvc` + H2) | 5 | Public `/health`, `401` on protected routes, signup privilege-escalation block, `ROLE_ADMIN` RBAC, live `User.enabled=false` JWT rejection, `400` validation JSON, end-to-end checkout -> stock drop -> loyalty -> `403` cross-store block -> full refund -> `409` duplicate refund |
| [`PosSystemApplicationTests`](src/test/java/com/tap/PosSystemApplicationTests.java) | Integration (`@SpringBootTest` + H2) | 1 | Full Spring application context & JPA schema initialization |

Run the entire test suite (standalone using H2 — no external MySQL required):

```powershell
# Windows
.\mvnw.cmd test

# Linux / macOS
./mvnw test
```

Latest verified result: `Tests run: 20, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`).

---

## Tech Stack & Project Structure

- **Language & Core:** Java 17, Spring Boot `4.0.2`, Spring Web MVC, Spring Security, Spring Data JPA (Hibernate ORM `7.2.x`), Jakarta Validation
- **Auth & Serialization:** JJWT `0.12.6`, BCrypt, Jackson, Lombok
- **Databases:** MySQL (`mysql-connector-j` in production/local), H2 (`MODE=MySQL` in tests)
- **Containerization & Hosting:** Multi-stage `Dockerfile` (`maven:3.9-eclipse-temurin-17` -> `eclipse-temurin:17-jre-jammy` with `-Xms256m -Xmx350m -XX:+UseSerialGC`), Render, Railway, Vercel

```text
pos-system/
├── Dockerfile                     # Multi-stage Java 17 container tuned for 512 MB RAM
├── .dockerignore
├── pom.xml                        # Dependencies (Boot 4.0.2, JJWT, MySQL, H2 test scope)
├── mvnw / mvnw.cmd
└── src/
    ├── main/
    │   ├── java/com/tap/
    │   │   ├── configuration/     # SecurityConfig, JwtProvider, JwtValidator, AccessRules
    │   │   ├── controller/        # 18 REST controllers (incl. Health, Subscription, Loyalty, CSV)
    │   │   ├── domain/            # UserRole, StoreStatus, PaymentType, OrderStatus
    │   │   ├── exceptions/        # GlobalExceptionHandler, ResourceNotFoundException, ConflictException, UserException
    │   │   ├── mapper/            # Static Entity <-> DTO mappers
    │   │   ├── modal/             # 13 JPA entities + 2 @Embeddable types
    │   │   ├── payload/           # dto/, response/, adminAnalytics/, storeAnalytics/, branchAnalytics/
    │   │   ├── repository/        # 13 Spring Data JPA repositories (incl. PESSIMISTIC_WRITE queries)
    │   │   └── service/           # Service interfaces, TenantAccessService & 16 service implementations
    │   └── resources/
    │       ├── application.properties       # Env-var driven config (PORT, DB_URL, JWT_SECRET, CORS)
    │       └── application-prod.properties  # Prod profile overrides (include-message=never, show-sql=false)
    └── test/
        ├── java/com/tap/          # 5 Mockito unit test suites + PosApiIntegrationTest + PosSystemApplicationTests
        └── resources/
            └── application.properties       # Isolated H2 in-memory MySQL-mode test config
```

---

## Local Setup, Docker & Environment Variables

### Environment Variables

| Variable | Required | Default | Description |
| :--- | :---: | :--- | :--- |
| `DB_PASSWORD` | ✅ | — | MySQL database password |
| `DB_URL` | ➖ | `jdbc:mysql://localhost:3306/pos_app` | JDBC connection URL |
| `DB_USERNAME` | ➖ | `root` | Database username |
| `PORT` | ➖ | `5000` | Server HTTP port (dynamically injected on Render/Railway) |
| `JWT_SECRET` | Recommended | Dev 32+ byte fallback | HMAC-SHA signing key (must be ≥ 32 bytes) |
| `JWT_EXPIRATION_MS` | ➖ | `86400000` (24h) | Access token lifetime in ms |
| `CORS_ALLOWED_ORIGINS` | ➖ | `http://localhost:5173` | Comma-separated allowed frontend origins |
| `APP_FRONTEND_URL` | ➖ | `http://localhost:5173` | Frontend base URL used in password reset links |
| `ERROR_INCLUDE_MESSAGE` | ➖ | `always` | Set to `never` in production |
| `SHOW_SQL` | ➖ | `true` | Set to `false` in production |

### Run Locally (Maven)

```powershell
# 1. Create MySQL database
# CREATE DATABASE pos_app CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

# 2. Set DB password & start Spring Boot
$env:DB_PASSWORD="your_mysql_password"
.\mvnw.cmd spring-boot:run
```

### Run via Docker

```bash
docker build -t multi-tenant-pos-backend .
docker run -p 5000:5000 \
  -e DB_URL="jdbc:mysql://host.docker.internal:3306/pos_app?useSSL=false&allowPublicKeyRetrieval=true" \
  -e DB_USERNAME="root" \
  -e DB_PASSWORD="your_mysql_password" \
  -e JWT_SECRET="replace-with-random-64-char-production-secret" \
  -e ERROR_INCLUDE_MESSAGE="never" \
  -e SHOW_SQL="false" \
  multi-tenant-pos-backend
```

---

## Future Improvements

- **Database Migrations:** Replace `ddl-auto=update` with versioned **Flyway** migrations (`V1__init.sql`).
- **Payment Gateway Webhooks:** Complete Razorpay order creation and HMAC-SHA256 signature verification (`razorpay-java` dependency already present).
- **CI/CD & Auth Enhancements:** GitHub Actions CI (`mvn test` + `npm run build`), `BigDecimal` monetary precision, list pagination (`Pageable`), login rate limiting, and refresh-token rotation.

---

## Author

**Daarivemula Vijay Kumar**
- Email: [dvk200507@gmail.com](mailto:dvk200507@gmail.com)
- LinkedIn: [linkedin.com/in/dvijaykumarr](https://linkedin.com/in/dvijaykumarr)
- GitHub: [github.com/dvijaykumarr](https://github.com/dvijaykumarr)
