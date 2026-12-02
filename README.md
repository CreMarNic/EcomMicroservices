# EcomMicroservices

An ecommerce portfolio project with a React/TypeScript frontend and three
Spring Boot services backed by separate PostgreSQL databases.

## Deployment architecture

The intended portfolio deployment uses Render for application hosting and Neon
for managed PostgreSQL:

| Component | Hosting | Database |
| --- | --- | --- |
| React frontend | Render Static Site | Calls the three backend APIs |
| Account service | Render Docker Web Service | Neon `account` |
| Catalog service | Render Docker Web Service | Neon `catalog` |
| Order service | Render Docker Web Service | Neon `order` |

The three databases belong to one Neon project. PostgreSQL is managed by Neon;
it is not deployed as a database container on Render. Each Java backend runs in
its own container, built from the shared `docker/backend.Dockerfile` with a
different `SERVICE` build argument. The static frontend is built into HTML, CSS,
JavaScript, and images; it does not run a Vite or Nginx server on Render.

**Status:** Neon is configured and has been tested with the local application.
Render configuration is prepared in `render.yaml`, but the services are not yet deployed. There is currently no public demo URL.

## Current development setup

The frontend runs locally through Vite, and the Java backends run locally in
IntelliJ IDEA. Each backend connects over TLS to its own database in one Neon
project. The application is not yet publicly deployed.

| Component | Local address | Database on Neon |
| --- | --- | --- |
| Frontend (React + Vite) | http://localhost:5173 | Accesses backend APIs |
| Account | http://localhost:8082 | `account` |
| Catalog | http://localhost:8081 | `catalog` |
| Order | http://localhost:8084 | `order` |

Locally, the frontend sends `/api` requests through Vite's proxy to the matching service.
On Render, separate build-time API URLs route requests directly to each backend.
The order service calls the account service to verify the authenticated user
before creating its local user reference for cart and order-history requests.

## Run locally with Neon

### Prerequisites

- JDK 25 and Maven for the Java services.
- Node.js 24 and npm for the frontend.
- IntelliJ IDEA with the `account`, `catalog`, and `order` Maven modules imported.
- A Neon project with three databases: `account`, `catalog`, and `order`.

Docker is not required to run the application with Neon. It is required for the
PostgreSQL integration tests and the alternative Docker Compose setup below.

### Configure each backend

In Neon, open **Connect**, select the appropriate database and its owner role,
and copy the direct connection details (Connection pooling off).

In IntelliJ, open **Run → Edit Configurations**. Create or select a Spring Boot
configuration for each module, using `org.example.Main` as its main class and
that module's classpath. Under **Environment variables**, add these entries:

| Variable | Value |
| --- | --- |
| `DB_URL` | The service-specific JDBC URL below |
| `DB_USERNAME` | Your Neon role, for example `neondb_owner` |
| `DB_PASSWORD` | Your Neon role's actual password |

Replace `<NEON_HOST>` in each URL with the hostname from your Neon connection
information. Do not paste the placeholder literally.

```text
Account: jdbc:postgresql://<NEON_HOST>:5432/account?sslmode=require
Catalog: jdbc:postgresql://<NEON_HOST>:5432/catalog?sslmode=require
Order:   jdbc:postgresql://<NEON_HOST>:5432/order?sslmode=require
```

In the environment-variable table, enter `DB_URL` in the **Name** column and
only the JDBC URL in **Value**, without quotes or a `DB_URL=` prefix.

The local defaults for service communication are:

- Account: `FRONTEND_URL=http://localhost:5173`.
- Order: `ACCOUNT_URL=http://localhost:8082`.
- Ports: account `8082`, catalog `8081`, order `8084`; override with `SERVER_PORT`.

Keep credentials in private run configurations or deployment environment
settings. Do not commit passwords or run-configuration files containing secrets.
Spring does not automatically load the root Compose `.env` file when launched
from IntelliJ. Without `DB_URL`, the application falls back to local PostgreSQL.

### Start and verify

1. Stop any Docker copies of the backends that occupy the same ports.
2. Run Account, Catalog, and Order in IntelliJ. Wait for `Started Main` in each
   console and check that the JDBC URL points to Neon.
3. From the project root, start the frontend:

   ```powershell
   cd frontend
   npm ci
   npm run dev
   ```

4. Open http://localhost:5173, register an account, and sign in.
5. In Neon, select each database under **Tables**. Check `account.users` and
   `catalog.products` (the notation here means database and table).

Hibernate uses `ddl-auto=update` to create/update tables for development. The
catalog seeder populates products on initial startup. Account and order data
persist in Neon when the local services stop. Existing local PostgreSQL/H2 data
is not automatically migrated to Neon; register a new account for a fresh database.

## Alternative: run everything with Docker Compose

This mode uses a local PostgreSQL container, not Neon. Compose explicitly sets
its own database URLs; IntelliJ's environment variables do not affect it.

Start Docker Desktop with Linux containers. Stop any IntelliJ backend processes
and Vite so ports 8081, 8082, 8084, and 5173 are available.

Before initializing a new database volume, restore the currently commented
`POSTGRES_PASSWORD` entry under `postgres.environment` in `docker-compose.yml`:

```yaml
POSTGRES_PASSWORD: ${DB_PASSWORD:-ecommerce_dev_password}
```

Copy `.env.example` to `.env` if you want to customize the local credentials and
ports. Defaults are `ecommerce` / `ecommerce_dev_password`, PostgreSQL port `5432`,
and frontend port `5173`. These credentials are for local development only.

From the project root:

```powershell
docker compose up --build -d
docker compose logs -f account catalog order
```

Open http://localhost:5173 after backend startup. The frontend container builds
React and serves it with Nginx, so no separate Vite process is needed.
Compose waits for PostgreSQL's health check before starting the backends.
`docker/postgres/init.sql` creates the three databases on a fresh volume.

To use local PostgreSQL with IntelliJ instead, start only the database:

```powershell
docker compose up -d postgres
```

Remove the Neon environment overrides from those run configurations or replace
them with local connection details. The application defaults match the Compose
credentials and `localhost:5432`. If you changed `POSTGRES_PORT`, adjust each
`DB_URL` accordingly.

### Stop and preserve local data

```powershell
docker compose stop
docker compose start
```

`docker compose down` removes containers and the network while preserving the
named PostgreSQL volume. Adding `-v` deletes that volume and its database data.
Changing `.env` does not update credentials already stored in an initialized
PostgreSQL volume. These commands do not delete or modify Neon databases.

## Tests

With Docker Desktop running and JDK 25/Maven available, run from the project root:

```powershell
mvn -f account/pom.xml test
mvn -f catalog/pom.xml test
mvn -f order/pom.xml test
```

Frontend routing tests and the production build:

```powershell
cd frontend
npm test
npx tsc --noEmit
npm run build
```

Catalog and order integration tests use disposable PostgreSQL containers through
Testcontainers, with their own connection settings. They do not use or clear
Neon or the development databases. Docker image builds skip tests, so run the
commands above separately.

The routing tests cover both local proxy URLs and separate deployed backend URLs,
including authorization-header handling. Backend web tests cover health responses,
allowed frontend preflight requests, and rejection of unconfigured origins.
The root `render.yaml` has also been checked against Render's Blueprint schema.
Public Render deployment verification remains a separate step after provisioning.

## Deployment status and remaining work

### Render frontend settings

Create a **Static Site** connected to this repository:

| Setting | Value |
| --- | --- |
| Root directory | `frontend` |
| Build command | `npm ci && npm run build` |
| Publish directory | `dist` |
| Node.js version | 24 |

Configure a final SPA rewrite from `/*` to `/index.html` so React routes such as
`/checkout` and `/orders` can be refreshed directly.

Set these **build-time** environment variables on the static site, replacing the
example service URLs with the actual public URLs Render assigns:

| Variable | Example value |
| --- | --- |
| `VITE_ACCOUNT_API_URL` | `https://YOUR-ACCOUNT-SERVICE.onrender.com/api` |
| `VITE_CATALOG_API_URL` | `https://YOUR-CATALOG-SERVICE.onrender.com/api` |
| `VITE_ORDER_API_URL` | `https://YOUR-ORDER-SERVICE.onrender.com/api` |

Include `/api` at the end of each URL. Set all three and rebuild the static site
when changing them. These values are public browser configuration; never put
passwords in `VITE_*` variables. No API proxy rewrites are needed: the frontend
calls each service directly. The only static-site rewrite is the SPA fallback.
All three backends restrict CORS to their configured `FRONTEND_URL` origin.
Local Vite and Docker continue to use `VITE_API_URL=/api` as the fallback.

### Render backend settings

Create three **Web Services**, selecting **Docker** as the runtime. Keep the
repository root as the Docker build context, with Dockerfile path
`docker/backend.Dockerfile`. Do not set the root directory to an individual
module: the shared Dockerfile copies files from `${SERVICE}/`.

| Service | `SERVICE` environment/build argument | Neon database |
| --- | --- | --- |
| Account | `account` | `account` |
| Catalog | `catalog` | `catalog` |
| Order | `order` | `order` |

Render passes service environment variables as build arguments when the
Dockerfile declares them. Set `SERVICE` for each build; database credentials
are consumed only at runtime and must not be added to the Dockerfile.

Set these environment variables separately for each backend in Render:

| Variable | Value |
| --- | --- |
| `DB_URL` | That service's Neon JDBC URL from the configuration section above |
| `DB_USERNAME` | Your Neon role |
| `DB_PASSWORD` | Your Neon password, entered privately in Render |
| `PORT` | Provided by Render; application reads it automatically |

Set `FRONTEND_URL` on **all three backends** to the static site's public HTTPS
origin (no path or trailing slash). Set
`ACCOUNT_URL` on Order to Account's public HTTPS URL. Free Render web services
cannot receive private-network traffic, so use public HTTPS URLs for calls
between these backends, not Compose names such as `http://account:8082`.
Each service exposes `/health` without authentication for Render health checks.
The shared Blueprint sets JVM memory limits suitable for the free instance;
actual memory usage should still be monitored.

The existing `docker-compose.yml` remains a local deployment option. It is not
the configuration used to deploy these separate Render services.

### Deployment sequence

1. Push the repository to GitHub, excluding local credentials and IDE files.
2. Create the three Docker services using the settings above, or use the root
   `render.yaml` Blueprint. It declares free backends and a static site, with
   no Render database. Fields marked `sync: false` are entered privately during
   setup; the Blueprint contains no database credentials.
3. Enter the three Neon connection settings for each service. Set Order's
   `ACCOUNT_URL` to Account's public HTTPS URL.
4. Create the static site and enter its three backend API URLs.
5. Set `FRONTEND_URL` on all backends to the actual static-site origin and
   redeploy them. If URLs were not known during Blueprint setup, update the
   environment values after Render assigns them and redeploy/rebuild as needed.
6. Verify `/health`, registration, login, products, and direct page refreshes.

Do not use IntelliJ's environment variables as a substitute for entering the
settings in Render: they apply only to the local process.

### Free hosting and portfolio scope

The target is a lightly used portfolio demo on free plans. Render backends can
sleep when idle and share a monthly free instance-hour allowance; startup delays
must be handled in the frontend. Neon has its own compute and storage quotas.
Check the providers' current limits before deployment; continuous availability
at no cost is not guaranteed.

Order imports missing products from catalog when adding to cart, preserving
catalog IDs. Set `CATALOG_URL` on the Render order service to catalog's actual
public HTTPS URL, without `/api` or a trailing slash, and redeploy order.
For existing Blueprints, add this variable manually in Render's Environment page.
Locally it defaults to `http://localhost:8081`; Compose uses `http://catalog:8081`.
Imported products are local snapshots. Later catalog edits and stock changes
are not synchronized; distributed inventory management remains unimplemented.
Before a public deployment, review authorization on cart/order endpoints and
replace development schema management with versioned migrations as appropriate.

### Hosting documentation

- [Render Docker deployments](https://render.com/docs/docker)
- [Render static sites](https://render.com/docs/static-sites)
- [Render redirects and rewrites](https://render.com/docs/redirects-rewrites)
- [Render free plan limits](https://render.com/docs/free)
- [Neon connection details](https://neon.com/docs/connect/connect-from-any-app)
- [Neon plan limits](https://neon.com/pricing)
