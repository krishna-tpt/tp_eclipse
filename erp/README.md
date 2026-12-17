# ERP – Purchase · Inventory · Sales · Payments (Spring Boot 3, JDK 17, PostgreSQL)

## Run
```bash
docker compose up -d            # PostgreSQL 16 (database erpdb is created for you)
#   or with your own PostgreSQL:  psql -U postgres -f database/01_create_database.sql
mvn spring-boot:run             # UI + API on http://localhost:8080
```
* **UI**: http://localhost:8080  (login screen -> dashboard; every API operation is available from the UI)

## Database & migrations (Flyway)
You only create the **empty database** `erpdb` (`database/01_create_database.sql`, or `docker compose up -d`).
On start **Flyway** runs `src/main/resources/db/migration/V1__init_schema.sql` (47 tables, indexes, unique + check
constraints) and Hibernate only **validates** that the schema matches the entities (`ddl-auto=validate`).
* `V1__init_schema.sql` - schema
* `V2__reference_data.sql` - units, GST slabs (0/5/12/18/28), default category, `MAIN` warehouse, company settings (idempotent)
* the first **SUPER_ADMIN** is created at startup by `DataSeeder` from `app.seed.admin-username/admin-password` (env-overridable),
  so no password hash is committed to git. User *roles* are an enum stored in `user_roles` - there is no roles table to fill.

### Optional sample data (development / demo only)
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=sample      # adds db/sample/V1000__sample_data.sql
```
Loads 3 suppliers, 3 customers (one with a credit limit), 9 products with brands/categories, a second warehouse (`BLR`),
opening stock **with matching ledger entries** (3 products are below minimum and 1 is out of stock, so the alerts show up
immediately) and one demo user per role - all with password `Demo@1234`:

| user | role | user | role |
|------|------|------|------|
| `demo_admin` | ADMIN | `sales_mgr` | SALES_MANAGER |
| `purchase_mgr` | PURCHASE_MANAGER | `sales_staff` | SALES_STAFF |
| `purchase_staff` | PURCHASE_STAFF | `accountant` | ACCOUNTANT |
| `inventory_mgr` | INVENTORY_MANAGER | `viewer` | VIEWER |

**Never enable the `sample` profile in production** (known passwords). Running later without it is fine.

Changing the model later:
1. change the entity, 2. add `V2__describe_change.sql` (never edit an applied migration),
3. `python tools/verify_schema.py [--with-sample]` (optional, no Docker: runs all migrations on an embedded PostgreSQL and diffs them with the entities),
4. `mvn verify`.

Already ran an older build that created tables with `ddl-auto=update`? Flyway adopts that database as V1 automatically
(`baseline-on-migrate`). Emergency switch if validation ever complains: `DDL_AUTO=none`.

## Tests
| Command | What runs |
|---------|-----------|
| `mvn test` | fast unit tests (`*Test`) |
| `mvn verify` | + Testcontainers integration tests (`*IT`) - **needs Docker**; they skip themselves when Docker is missing |

Integration tests boot the real app on a throw-away PostgreSQL 16 container (Flyway + `validate` + Security):
* `SampleDataIT` (profile `sample`) - every demo user logs in, role limits hold, alerts + opening stock/ledger consistent, a full sale runs on sample data
* `DatabaseAndMigrationIT` - migrations V1+V2 applied, seed data, DB check/unique constraints, 40 parallel document numbers are unique + gapless
* `SecurityIT` - login, 401/403 matrix per role, SUPER_ADMIN protection, logout revocation, instant lock-out of deactivated users, field validation errors
* `PurchaseToSalesFlowIT` - the requirement scenario: PO 100 / received 80 / damaged 5 => stock 75, pending 20; duplicate + over-receipt refused;
  GST invoices, partial payment, reservation 50 of 75, second order refused, delivery, collection, receipt, ledger == stock, GST/profit report deltas;
  credit-limit block; sales/purchase returns
* `StockConcurrencyIT` - 6 parallel approvals on 10 pieces => exactly 3 succeed; parallel deliveries and parallel negative adjustments never push stock below zero
CI: `.github/workflows/ci.yml` runs `mvn verify` on every push.

## Modules (Phase 1-7)
| # | Module | Base path |
|---|--------|-----------|
| 1 | Dashboard | `/api/dashboard` |
| 2 | Master data (products, categories, brands, units, taxes, suppliers, customers, warehouses, company settings, payment methods) | `/api/master/**` |
| 3 | Purchase (PR -> approval -> RFQ -> quotations/comparison -> PO -> approval -> GRN -> invoice -> return) | `/api/purchase/**` |
| 4 | Inventory (stock, ledger, adjustments, physical verification, transfers, batches/expiry, valuation, alerts) | `/api/inventory/**` |
| 5 | Sales (quotation -> SO -> approval(credit check + reservation) -> delivery -> invoice -> return) | `/api/sales/**` |
| 6 | Payments (supplier payments, customer collections, advance, outstanding, receipt) | `/api/payments/**` |
| 7 | Reports (purchase, sales, stock, low stock, warehouse, supplier, customer, outstanding, GST, profit) | `/api/reports/**` |
| – | Users/roles, audit log, notifications | `/api/users`, `/api/audit-logs`, `/api/notifications` |

## Roles
SUPER_ADMIN, ADMIN, PURCHASE_MANAGER, PURCHASE_STAFF, INVENTORY_MANAGER, SALES_MANAGER, SALES_STAFF, ACCOUNTANT, VIEWER.
All GET endpoints = any logged-in role (VIEWER is read-only). Write endpoints are protected by `@PreAuthorize`
meta-annotations in `security/Perm.java`.

## Key business rules implemented
* All stock changes go through `InventoryService` only: row lock + `@Version`, same DB transaction as the document,
  immutable ledger (`stock_movements`), never negative, `reserved <= physical`.
* GRN: `received = accepted + damaged + rejected`; only **accepted** goes to sellable stock, **damaged** goes to a
  separate bucket, over-receipt is refused, `(PO, reference_no)` unique => no duplicate GRN. PO 100 / received 80 /
  damaged 5 => stock +75, pending 20.
* Sales: approval checks customer credit limit and **reserves** stock; delivery reduces physical **and** reserved
  (15 in stock, order 10 => reserved 10, available 5; after delivery physical 5, reserved 0).
* Invoice totals/GST are always computed by the backend. Documents numbers: `PO-2026-000001` (unique, DB sequence).
* Outstanding = opening balance + invoices - payments - returns (negative = advance/credit).
* Weighted-average costing per (product, warehouse); FEFO batch consumption; low / out-of-stock notifications.

## Quick end-to-end walk-through (Swagger or curl)
1. `POST /api/auth/login` -> token
2. `POST /api/master/suppliers`, `/customers`; `POST /api/master/products` (use seeded category/unit ids)
3. Purchase: `POST /api/purchase/orders` -> `/submit` -> `/approve`
   -> `POST /api/purchase/grns` {purchaseOrderId, referenceNo, items:[{poItemId, acceptedQty, damagedQty, rejectedQty}]}
   -> `POST /api/purchase/invoices/from-grn/{grnId}` -> `POST /api/payments/supplier`
   (full path with PR/RFQ: requisitions -> rfqs -> quotations -> `/quotations/{id}/select` -> `/orders/from-quotation/{id}`)
4. `GET /api/inventory/stock` and `/api/inventory/ledger` -> stock is +accepted qty
5. Sales: `POST /api/sales/orders` -> `/submit` -> `/approve` (reserves) -> `POST /api/sales/deliveries`
   -> `POST /api/sales/invoices/from-delivery/{id}` -> `POST /api/payments/customer`
6. `GET /api/dashboard`, `/api/reports/gst`, `/api/reports/profit`, `/api/reports/outstanding`

## Not included / honest notes
* Maven Central / Docker were not reachable where this was written. Verified there: Java parses, the UI runs against a mocked API
  (jsdom), and the Flyway SQL runs on a real PostgreSQL 16 and matches every entity. NOT verified: compilation with the real
  dependencies and the *IT tests. **Run `mvn clean verify` first** and expect to fix small issues.
* Not implemented: serial-number tracking, sales enquiry document, warehouse locations (bins), separate quality-inspection
  step (GRN accepted/damaged/rejected covers it), invoice cancellation, WebSocket push.
* Quantities are whole numbers (int). Switch to BigDecimal if you sell by weight/length.
* Master-data endpoints return entities directly (flat, no lazy relations); all transactional documents use DTOs.
* Logout token revocation is in-memory (use Redis/DB if you run several instances).
* GST CGST/SGST split assumes intra-state (50/50).
