<div align="center">

# Multi-Tenant SaaS Point of Sale System

**Multi-store retail billing, inventory control, shift reconciliation, and role-scoped analytics**

[![Java](https://img.shields.io/badge/Java-17-orange.svg)](https://openjdk.org/projects/jdk/17/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.2-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Spring Security](https://img.shields.io/badge/Security-Stateless%20JWT%20%2B%205--Role%20RBAC-blue.svg)](#security)
[![Tests](https://img.shields.io/badge/Tests-20%20passing-success.svg)](#testing)
[![Docker](https://img.shields.io/badge/Docker-multi--stage-2496ED.svg)](Dockerfile)

[**Live App**](https://multi-tenant-pos-system.vercel.app) ·[**API Docs**](https://multi-tenant-pos-system.onrender.com/swagger-ui.html) · [**API Health**](https://multi-tenant-pos-system.onrender.com/health) · [**Frontend Repo**](https://github.com/dvijaykumarr/pos-frontend) 

</div>

---

## Highlights

| Area | What it does |
| :--- | :--- |
| **API** | **110 REST endpoints** across **18 controllers** (`13` JPA entities, `13` repositories, `16` services) |
| **Security** | Stateless JWT auth (`JwtValidator`) + `5`-role `@PreAuthorize` RBAC with live `User.enabled` revocation |
| **Multi-tenancy** | `TenantAccessService` enforces store/branch ownership on every query & mutation (blocks cross-tenant IDOR) |
| **Concurrency** | `PESSIMISTIC_WRITE` row locks acquired in deterministic `TreeMap` order + unique `(branch_id, product_id)` constraint |
| **Data integrity** | `@Transactional` checkout with authoritative server-side pricing, clamped discounts, and GST calculation |
| **Quality** | **20 automated tests** (`14` JUnit 5/Mockito unit tests + `6` `@SpringBootTest` H2 `MockMvc` integration tests) |
| **API Docs** | Interactive [Swagger UI](https://multi-tenant-pos-system.onrender.com/swagger-ui.html) (OpenAPI) to explore and test endpoints |
| **Deployment** | Multi-stage Dockerized API on **Render**, React SPA on **Vercel**, Managed MySQL on **Railway** |

---

## Try the Live Demo

Open [https://multi-tenant-pos-system.vercel.app](https://multi-tenant-pos-system.vercel.app) and sign in to demo store (all accounts use password `Demo@1234`):
## API Documentation (Swagger UI)

Explore and test the REST APIs in your browser:
**[Open Swagger UI](https://multi-tenant-pos-system.onrender.com/swagger-ui.html)**

1. Run `POST /auth/login` with a demo account from the table above.
2. Copy the token from the response.
3. Click **Authorize** and paste the token.
4. Try any endpoint allowed for that role. Other roles receive `403 Forbidden`.

> The first request may take 15–45 seconds while the server wakes up.

| Role | Email | What to Explore |
| :--- | :--- | :--- |
| **Store Owner** | `owner@demo.com` | Branches, store/branch staff, catalog, subscription upgrades, store analytics |
| **Store Manager** | `storemgr@demo.com` | Branches, catalog, store alerts, sales & category performance |
| **Branch Manager** | `bm1@demo.com` | Branch inventory & bulk CSV import, transactions, refunds, branch analytics |
| **Cashier** | `cashier1@demo.com` | POS terminal (`F1`–`F3`/`Ctrl+Enter`, SKU scan), shifts, refunds, loyalty points |

> *Free-tier Render/Railway instances may sleep after inactivity; the initial wake-up request takes ~15–45 seconds.*

---

## Features

- **Point of sale:** SKU barcode-scan entry, keyboard shortcuts (`F1` Search, `F2` Discount, `F3` Customer, `Ctrl+Enter` Pay), held orders, Cash/Card/UPI checkout with change calculation, printable/PDF GST invoices.
- **Catalog & inventory:** Store-wide catalog with unique SKUs, branch-level stock tracking, transactional bulk CSV stock upsert (`productId` or `SKU`).
- **Refunds & shifts:** Partial and full refunds with duplicate `409 Conflict` protection, automatic stock restoration on full returns, multiple daily cashier shifts with payment breakdowns.
- **Customers & subscriptions:** Store-scoped customer records, automatic loyalty accrual (`floor(total / 100)`), DB-seeded SaaS subscription plans (`Starter`, `Growth`, `Enterprise`).
- **Analytics:** Role-scoped dashboards for branch sales, top cashiers/products, category trends, low-stock/refund-spike alerts, and platform metrics.

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Backend** | Java 17, Spring Boot 4.0.2, Spring Security, Spring Data JPA (Hibernate 7), Jakarta Validation, JJWT 0.12.6, Lombok |
| **Frontend** | React 19, Vite, Redux Toolkit, Tailwind CSS, Recharts |
| **Database** | MySQL (`mysql-connector-j`), H2 in-memory MySQL mode (tests) |
| **DevOps** | Docker (multi-stage tuned for 512 MB RAM), Maven Wrapper, Vercel, Render, Railway |

---

## Architecture

```mermaid
flowchart LR
    UI["React 19 SPA<br/>Vercel"] -->|"HTTPS + Bearer JWT"| SEC["Security Filter Chain<br/>CORS + JwtValidator"]
    subgraph API["Spring Boot Docker API (Render)"]
        SEC --> C["18 Controllers<br/>@Valid + @PreAuthorize"]
        C --> S["16 Services (@Transactional)<br/>TenantAccessService + Business Logic"]
        S --> R["13 JPA Repositories<br/>JPQL + PESSIMISTIC_WRITE"]
    end
    R --> DB[("Managed MySQL<br/>Railway")]
```

Built as a layered monolith (`Controller → Service → Repository`) using **DTO and Static Mapper patterns** to decouple persistence entities from API contracts, paired with a centralized `@RestControllerAdvice` (`GlobalExceptionHandler`).

---

## Engineering Decisions

### Safe Concurrent Checkout & Idempotent Refunds

```mermaid
sequenceDiagram
    participant C as Cashier
    participant O as OrderServiceImpl
    participant DB as MySQL (inventory / orders)
    C->>O: Submit cart (with client totalAmount)
    O->>O: Sort productIds via TreeMap (prevents deadlocks)
    O->>DB: SELECT ... FOR UPDATE (PESSIMISTIC_WRITE)
    alt Insufficient stock
        O-->>C: Reject & roll back entire transaction
    else Stock available
        O->>O: Recompute subtotal, clamped discount & store GST tax
        O->>DB: Deduct stock, save order, award loyalty points
        O-->>C: 200 OK OrderDto
    end
```

- **Deadlock & oversell prevention:** `OrderServiceImpl` and `RefundServiceImpl` acquire `PESSIMISTIC_WRITE` row locks sorted deterministically by `productId` via `TreeMap`, backed by a composite unique index `uk_inventory_branch_product` on `(branch_id, product_id)`.
- **Zero client price trust:** Client `totalAmount` is ignored; `subtotal`, clamped discounts (`PERCENTAGE` `0–100%`, `FIXED` `0–subtotal`), store `taxRate` (default `18%`), and `totalAmount` are calculated strictly server-side.
- **Idempotent refunds:** `createRefund` locks the parent `Order` (`findByIdForUpdate`), validates remaining refundable balance, blocks duplicate/cancelled refunds (`409 Conflict`), and restores branch inventory on full refunds.

### Security

- **Stateless JWT + live revocation:** HMAC-signed JWTs validate signature, issuer, and expiry via `JwtProvider`, while `JwtValidator` checks live `User.enabled` state in DB on every request so disabled employees lose access immediately.
- **Defense-in-depth RBAC:** URL rules (`anyRequest().denyAll()`), method-level `@PreAuthorize(AccessRules.*)`, and `TenantAccessService` (`assertSameStore`, `assertSameBranch`) block cross-store/cross-branch IDOR (`403 Forbidden`).
- **Privilege escalation guards:** `POST /auth/signup` forces `ROLE_STORE_ADMIN`; the employee API rejects `ROLE_ADMIN` and `ROLE_STORE_ADMIN` creation.
- **Production error hygiene:** `GlobalExceptionHandler` returns uniform `400/401/403/404/409` JSON errors (including structured `fieldErrors` on validation failures) and suppresses internal messages when `ERROR_INCLUDE_MESSAGE=never`.

---

## Roles

| Role | Scope |
| :--- | :--- |
| `ROLE_ADMIN` | Platform governance: store moderation (`ACTIVE`/`BLOCKED` + reason), subscription plans, platform stats |
| `ROLE_STORE_ADMIN` | Owns a store: branches, store/branch employees, catalog, subscriptions, store analytics |
| `ROLE_STORE_MANAGER` | Branches, catalog, inventory, branch staff, store analytics & operational alerts |
| `ROLE_BRANCH_MANAGER` | Branch stock & CSV import, branch staff, orders, refunds, transactions, branch analytics |
| `ROLE_BRANCH_CASHIER` | POS billing, shift lifecycle, refunds, customer management & loyalty points |

---

## Data Model

```mermaid
erDiagram
    STORE ||--o{ BRANCH : has
    STORE ||--o{ USER : employs
    STORE ||--o{ PRODUCT : owns
    STORE ||--o{ CUSTOMER : serves
    CATEGORY ||--o{ PRODUCT : groups
    BRANCH ||--o{ INVENTORY : stocks
    PRODUCT ||--o{ INVENTORY : tracked_in
    BRANCH ||--o{ ORDER : processes
    ORDER ||--|{ ORDER_ITEM : contains
    ORDER ||--o{ REFUND : has
    BRANCH ||--o{ SHIFT_REPORT : records
    STORE ||--o{ SUBSCRIPTION : holds
    SUBSCRIPTION_PLAN ||--o{ SUBSCRIPTION : defines
```

---

## API Overview

| Module | Base Path | Key Endpoints |
| :--- | :--- | :--- |
| **Health & Auth** | `/health`, `/auth` | `GET /health`, `POST /signup`, `/login`, `/forgot-password`, `/reset-password` |
| **Users & Staff** | `/api/users`, `/api/employees` | Profile, store/branch staff CRUD, enable/disable toggle, password reset |
| **Org & Catalog** | `/api/stores`, `/api/branches`, `/api/categories`, `/api/products` | Onboarding, moderation + reason, branch timings, SKU/keyword search |
| **Inventory** | `/api/inventories` | Branch stock CRUD + `POST /branch/{id}/import` (bulk CSV upsert) |
| **POS & Customers** | `/api/orders`, `/api/refunds`, `/api/shift-reports`, `/api/customers` | Checkout, locked refunds, shift start/end/current, `PATCH /{id}/loyalty-points` |
| **Analytics & SaaS** | `/api/branch-analytics`, `/api/store/analytics`, `/api/super-admin/dashboard`, `/api/subscriptions` | Role-scoped sales/category charts, alerts, seeded plan subscriptions |

---

## Getting Started

**Prerequisites:** JDK 17+, MySQL 8+, Git

```bash
git clone https://github.com/dvijaykumarr/multi-tenant-pos-system.git
cd multi-tenant-pos-system
mysql -u root -p -e "CREATE DATABASE pos_app;"

export DB_PASSWORD="your_password"
export JWT_SECRET="$(openssl rand -base64 48)"
./mvnw spring-boot:run
```

On Windows (PowerShell), set variables with `$env:DB_PASSWORD="your_password"` and run `.\mvnw.cmd spring-boot:run`. API starts on `http://localhost:5000`.

### Docker

```bash
docker build -t pos-backend .
docker run -p 5000:5000 \
  -e DB_URL="jdbc:mysql://host.docker.internal:3306/pos_app?useSSL=false&allowPublicKeyRetrieval=true" \
  -e DB_USERNAME="root" \
  -e DB_PASSWORD="your_password" \
  -e JWT_SECRET="your_random_secret_of_32_bytes_or_more" \
  -e ERROR_INCLUDE_MESSAGE="never" \
  -e SHOW_SQL="false" \
  pos-backend
```

### Configuration

| Variable | Purpose | Default |
| :--- | :--- | :--- |
| `DB_URL` | JDBC connection URL | `jdbc:mysql://localhost:3306/pos_app` |
| `DB_USERNAME` | Database user | `root` |
| `DB_PASSWORD` | Database password | required |
| `JWT_SECRET` | HMAC signing key (`32+` bytes) | dev fallback *(override in prod)* |
| `JWT_EXPIRATION_MS` | Token lifetime (ms) | `86400000` |
| `CORS_ALLOWED_ORIGINS` | Allowed frontend origins | `http://localhost:5173` |
| `APP_FRONTEND_URL` | Base URL for password reset links | `http://localhost:5173` |
| `PORT` | Server HTTP port | `5000` |
| `ERROR_INCLUDE_MESSAGE` | Error detail policy (`never` in prod) | `always` |
| `SHOW_SQL` | Hibernate SQL logging (`false` in prod) | `true` |

---

## Testing

```bash
./mvnw test
```

Runs standalone against **H2 in-memory MySQL mode** (`NON_KEYWORDS=USER`) with zero external DB setup (`20` passing tests):
- **Mockito Unit Tests (`14`):** `OrderServiceImplTest` (server pricing, `TreeMap` lock order, insufficient stock, store mismatch), `RefundServiceImplTest` (partial/full stock restore, `409` duplicate guard), `TenantAccessServiceTest`, `ShiftReportServiceImplTest`, `AuthServiceImplTest`.
- **Spring Boot + MockMvc Integration Tests (`6`):** `PosSystemApplicationTests` + `PosApiIntegrationTest` covering public `/health`, `401` auth checks, signup privilege-escalation blocking, `ROLE_ADMIN` RBAC, live `User.enabled=false` revocation, `400` validation JSON, and end-to-end checkout -> stock drop -> loyalty -> `403` cross-store isolation -> full refund -> `409` duplicate refund.

---

## Roadmap

- [ ] Interactive OpenAPI / Swagger UI (`springdoc-openapi`)
- [ ] Versioned database migrations with **Flyway**
- [ ] Live Razorpay webhook & HMAC signature verification (`razorpay-java` dependency included)
- [ ] GitHub Actions CI pipeline (`mvn test` + `npm run build`)
- [ ] `BigDecimal` monetary precision, `Pageable` endpoints, login rate limiting, refresh-token rotation

---

## Author

**Daarivemula Vijay Kumar**
[GitHub](https://github.com/dvijaykumarr) · [LinkedIn](https://linkedin.com/in/dvijaykumarr) · [Email](mailto:dvk200507@gmail.com)
