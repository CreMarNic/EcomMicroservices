# EcomMicroservices

A deployed ecommerce portfolio project built with React, TypeScript, Java,
Spring Boot, and PostgreSQL. Three independently deployed services own account,
catalog, and order data.

**[Open the live demo](https://ecom-frontend-oczu.onrender.com)** ·
[Source code](https://github.com/CreMarNic/EcomMicroservices)

The first request can take a minute while the free backend services wake up.
Create a test account to explore. Checkout creates a demo order: no payment is
collected and nothing is shipped. Do not enter real payment or sensitive data.

## A two-minute tour

1. Register a test account and sign in.
2. Search the catalog and add two products to your cart.
3. Open Cart, change a quantity, and remove an item.
4. Place a demo order and inspect Orders.
5. Refresh, log out, and sign in again: your order remains in PostgreSQL.

## Screenshots

These screenshots show the local Docker QA deployment running the same source
with disposable test data. They are a preview if the hosted demo is waking up.

![Product catalog](docs/screenshots/catalog.png)
![Cart and demo checkout](docs/screenshots/checkout.png)
![Saved orders](docs/screenshots/orders.png)

## Architecture

```mermaid
flowchart LR
    Browser[React frontend — Render Static Site]
    Browser --> Account[Account — Render Docker]
    Browser --> Catalog[Catalog — Render Docker]
    Browser --> Order[Order — Render Docker]
    Order -->|Verify identity and roles| Account
    Catalog -->|Verify admin role| Account
    Order -->|Import missing products| Catalog
    Account --> A[(Neon: account)]
    Catalog --> C[(Neon: catalog)]
    Order --> O[(Neon: order)]
```

| Service | Responsibility | Local port |
| --- | --- | --- |
| Account | Registration, BCrypt password hashes, identity and admin roles | 8082 |
| Catalog | Product browsing and administrator-only product changes | 8081 |
| Order | User-owned carts, quantities, checkout and order history | 8084 |
| Frontend | Shopping UI and per-service API routing | 5173 |

Each backend is built from `docker/backend.Dockerfile` with a different `SERVICE`
build argument. `render.yaml` defines three Docker web services and one static
site. Neon manages three databases in one project; PostgreSQL is not a Render
container. `docker-compose.yml` is an alternative local deployment.

## Implemented behavior and design decisions

- Account owns credentials. Other services verify Basic Authorization with
  Account over HTTP locally and HTTPS on Render; they do not share its database.
- Browser credentials are kept in session storage for the current tab, cleared
  on logout, and sent only to account/order. Older persistent credentials are
  removed on load. The account API is stateless.
- Order checks the authenticated user's ID for carts, checkout, history, order
  lookup, and deletion. Administrative routes require a verified `ROLE_ADMIN`.
- Administrator access is disabled unless `APP_ADMIN_PASSWORD` is configured.
  Registering the admin email alone does not grant administrator privileges.
- Missing catalog products are imported as order-side snapshots with the same
  IDs. Cart display order is stable after quantity changes.
- Checkout stores item prices, decrements order-side stock, and clears the cart
  in one local transaction. Insufficient stock rolls back that transaction.
- The displayed checkout total matches the saved item total; there are no fake
  taxes, shipping charges, delivery dates, or payment processing.
- Loading notices explain cold starts. Retry controls and user-facing errors
  replace API URLs, user IDs, and authentication debug information.

## Run locally with Docker

Prerequisites: Docker Desktop with Compose v2.

```bash
cp .env.example .env
# Edit .env for local-only settings; do not commit it.
docker compose up --build -d
```

Open http://localhost:5173. The local PostgreSQL container creates the `account`,
`catalog`, and `order` databases. Its named volume survives restarts.

```bash
docker compose down
```

Do not add `-v` if you want to keep local data. The committed development
credentials are only defaults for this loopback-bound local setup, not Neon
credentials.

## Run in IntelliJ with Neon

Use JDK 25, Maven, Node.js 24, and npm. Import the three Maven modules and run
`org.example.Main` using the matching module's classpath.

For each backend, set these in its IntelliJ run configuration:

| Variable | Value |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://<neon-host>:5432/<database>?sslmode=require` |
| `DB_USERNAME` | Your Neon database role |
| `DB_PASSWORD` | That role's password |
| `FRONTEND_URL` | `http://localhost:5173` |

Replace `<database>` with `account`, `catalog`, or `order`. Account defaults to
8082, catalog to 8081, and order to 8084. `PORT` overrides `SERVER_PORT` when set.
Catalog and order use `ACCOUNT_URL` (default `http://localhost:8082`); order also
uses `CATALOG_URL` (default `http://localhost:8081`).

```bash
cd frontend
npm ci
npm run dev
```

Vite proxies local `/api` requests to the matching backend.

## Render configuration

Connect this GitHub repository through **New → Blueprint**, branch `main`, file
`render.yaml`. The databases stay on Neon. Supply secrets in Render's Environment
page, never in the repository or frontend variables.

| Service | Required environment settings |
| --- | --- |
| All backends | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `FRONTEND_URL` |
| Catalog | `ACCOUNT_URL` = actual account HTTPS origin |
| Order | `ACCOUNT_URL` = actual account HTTPS origin; `CATALOG_URL` = actual catalog HTTPS origin |
| Frontend | `VITE_ACCOUNT_API_URL`, `VITE_CATALOG_API_URL`, `VITE_ORDER_API_URL` |

`FRONTEND_URL` is `https://ecom-frontend-oczu.onrender.com` for the current demo,
without a trailing slash. Backend-to-backend URLs have **no `/api` suffix**.
The three frontend API values each end in **`/api`**. Copy assigned Render URLs;
service names do not guarantee an identical hostname.

For an existing Blueprint, add new `sync: false` variables manually. In
particular, **catalog now needs `ACCOUNT_URL=https://ecom-account.onrender.com`**.
Rebuild the frontend after changing its variables. Deploy Account first when
updating the identity response; it now includes verified roles.

Each backend exposes public `GET /health`. A healthy root `/` is not required;
account protects it. A green health response is a startup check, not a complete
shopping-flow test.

## Verification

Backend tests use disposable Testcontainers PostgreSQL databases, not Neon:

```bash
mvn -f account/pom.xml test
mvn -f catalog/pom.xml test
mvn -f order/pom.xml test
cd frontend
npm ci
npm test
npx tsc --noEmit
npm run build
```

Tests cover account hashing and admin-role escalation, catalog CRUD/validation,
upstream identity verification, missing product import, cart persistence,
checkout rollback, ownership rejection, admin-route rejection, and CORS.
Frontend tests cover per-service routing and credential isolation.

Run the complete browser flow from the repository root:

```bash
docker compose --env-file .env.example -p portfolio-qa -f docker-compose.yml -f docker-compose.qa.yml up -d --build
cd frontend
npx playwright install chromium
npm run test:e2e
```

The browser test is fixed to `localhost:5188`. It registers disposable test
accounts, exercises cart edits, checkout, refresh, logout/sign-in, and forbidden
cross-user/admin requests. It also regenerates the README screenshots. On a
machine with Edge installed, `PLAYWRIGHT_CHANNEL=msedge npm run test:e2e` is an
alternative in Git Bash.

After testing, remove **only this disposable QA deployment** from the root:

```bash
docker compose --env-file .env.example -p portfolio-qa -f docker-compose.yml -f docker-compose.qa.yml down -v
```

## Limits and next improvements

This is a portfolio demonstration, not a production shop.

- Product imports are snapshots. Later catalog edits and stock changes are not
  synchronized. Inventory reservations, concurrency control, and idempotent
  checkout across services remain future work.
- Basic authentication with browser session storage is a deliberate demo
  simplification, not a substitute for an audited OIDC/session design. There
  is no password reset, email verification, or abuse/rate limiting yet.
- Hibernate `ddl-auto=update` is convenient for development. Versioned database
  migrations and an operational backup/restore process are future work.
- There is no payment gateway, real shipping, or admin UI.
- Free hosting can sleep and has usage limits; continuous availability is not
  guaranteed. The screenshots let reviewers inspect the project while it starts.

## Secret handling

`.env`, IntelliJ `.idea`/`.run` configurations, build output, and test traces are
ignored. `.env.example` contains local defaults only. Never put database secrets
in `VITE_*` variables: they become public browser code.

If a password has been exposed, rotate it in Neon and update every Render and
IntelliJ configuration using that role. Do not commit the replacement. See
[the deployment checklist](docs/deployment-checklist.md) for the remaining
operator steps and release verification.

## Hosting references

- [Render Blueprints](https://render.com/docs/infrastructure-as-code)
- [Render environment variables](https://render.com/docs/configure-environment-variables)
- [Render free plan](https://render.com/docs/free)
- [Neon connection details](https://neon.com/docs/connect/connect-from-any-app)
