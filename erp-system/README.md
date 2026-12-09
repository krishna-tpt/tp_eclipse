# ERP System (Java 17 + Spring Boot + PostgreSQL)

A modular ERP backend MVP for master data, purchase, inventory, sales, payments, JWT authentication, dashboard KPIs, and reports. It uses Java 17 language compatibility, Spring Boot 3.4, Spring Security, Spring JDBC for explicit SQL/locking, Flyway migrations, and PostgreSQL 16. OpenAPI UI is available at `/swagger-ui.html`.

## Phase mapping (interpreted from the supplied requirements)

1. Project foundation, PostgreSQL schema, migrations, API docs, and common security.
2. JWT login, BCrypt password storage, role claims, and initial administrator bootstrap.
3. Master data: products, categories, suppliers, customers, units, warehouses.
4. Purchasing: purchase order lifecycle, approvals, partial GRN, accepted/damaged/rejected counts.
5. Inventory: warehouse stock, ledger, adjustments, transfers, row locks and nonnegative stock.
6. Sales: order workflow, stock reservation on approval, partial deliveries, delivery stock deduction.
7. Payments, dashboard KPIs, low-stock, GST, profit, sales and purchase reports.

The attachment itself stops mid-way through its inventory rules and does not include a numbered phase plan. This phase mapping is a practical implementation sequence inferred from the requirements; not every listed enterprise capability is implemented in this MVP. There is no React frontend, RFQ/quotation module, formal purchase/sales invoice lifecycle, returns, batch/serial/expiry management, granular permission matrix, or accounting-grade open-item reconciliation yet.

## Run locally

Prerequisites: JDK 17+, Maven 3.9+, Docker (for the bundled PostgreSQL). The project targets Java 17; a newer installed JDK also works.

```bash
cd erp-system
export DB_PASSWORD='choose-a-local-db-password'
export ERP_ADMIN_USER='admin'
export ERP_ADMIN_PASSWORD='choose-at-least-12-characters'
export JWT_SECRET='replace-with-a-random-secret-of-at-least-32-bytes'
docker compose up -d postgres
mvn spring-boot:run
```

For a non-container PostgreSQL instance set `DB_URL`, `DB_USER`, and `DB_PASSWORD`. Flyway applies `src/main/resources/db/migration` automatically. The first app startup creates the super-admin only if the user table is empty and both `ERP_ADMIN_USER` and `ERP_ADMIN_PASSWORD` (12+ chars) are configured. If no bootstrap credentials are configured, login is unavailable until an administrator is provisioned through a secure deployment process. Do not use the illustrative local DB password in production.

## Authentication

`POST /api/auth/login` with `{"username":"...","password":"..."}` returns a bearer access token. Send it as `Authorization: Bearer <accessToken>`. The default access-token lifetime is 240 minutes. Change `JWT_SECRET` in every non-local deployment. User registration is intentionally not public.

Roles currently recognized in authorization checks: `SUPER_ADMIN`, `ADMIN`, `PURCHASE_MANAGER`, `PURCHASE_STAFF`, `INVENTORY_MANAGER`, `SALES_MANAGER`, `SALES_STAFF`, `ACCOUNTANT`, `VIEWER`.

## Main endpoints

- `GET/POST/PUT/DELETE /api/masters/{products|categories|suppliers|customers|units|warehouses}`; `DELETE` deactivates records where supported.
- `POST /api/purchases/orders`, `POST /api/purchases/orders/{id}/approve`, `/reject`, `POST /api/purchases/receipts`, `GET /api/purchases/orders`, `GET /api/purchases/report`.
- `GET /api/inventory/stock`, `GET /api/inventory/ledger`, `POST /api/inventory/movements`, `POST /api/inventory/transfers`.
- `POST /api/sales/orders`, `POST /api/sales/orders/{id}/approve`, `POST /api/sales/orders/{id}/deliveries`, `GET /api/sales/orders`.
- `POST/GET /api/payments`.
- `GET /api/reports/dashboard`, `/stock`, `/low-stock`, `/sales`, `/purchases`, `/gst`, `/outstanding`, `/profit`.
- `GET /actuator/health`, `/swagger-ui.html`.

API monetary/quantity values are decimal strings or JSON numbers; all server calculations use PostgreSQL `NUMERIC` / Java `BigDecimal`. A GRN increments physical stock only by accepted quantity. Sales approval locks stock rows and reserves units; delivery atomically reduces both physical and reserved stock. Stock movement rows are append-only in normal application flows.

## Notes before production

Add integration tests with Testcontainers or a dedicated PostgreSQL test DB; configure TLS, secret management, backups, database least privilege, structured audit/event logging, rate limiting, token revocation strategy, and deployment monitoring. Review the workflow and accounting rules with business owners before using this as a system of record. Current outstanding figures are indicative document totals, not ledger-based balances; payments are recorded independently and do not yet settle document balances.
