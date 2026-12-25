# Stock Inventory API

Spring Boot 3 REST API backed by MySQL. The API provides product and inventory management, sales, orders, customers, suppliers, reports, and account registration/login.

## Requirements

- Java 21
- Maven 3.9+
- MySQL 8+

## Configuration and run

Set the database password and a private JWT signing secret of at least 32 bytes before starting the API. Do not commit either value.

```powershell
$env:DB_PASSWORD = "<your-mysql-password>"
$env:JWT_SECRET = "<a-random-secret-at-least-32-bytes-long>"
mvn spring-boot:run
```

Optional environment variables:

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_URL` | Local `inventory_db1` MySQL database | JDBC connection URL |
| `DB_USER` | `root` | MySQL username |
| `DB_PASSWORD` | Empty | MySQL password |
| `JWT_SECRET` | Required | HMAC-SHA256 signing key; minimum 32 UTF-8 bytes |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | Comma-separated frontend origins |
| `SERVER_PORT` | `8080` | HTTP port |

Hibernate updates the local schema on startup. The API seeds sample products only when the products table is empty.

## Personal account

Registration creates an independent inventory for each account. Keep REPORT_ADMIN set to the previous owner's email when upgrading existing data. The local Windows profile supports per-account Gmail setup in Settings. See the root README for details.

## Authentication

`POST /api/auth/register` and `POST /api/auth/login` return an access token:

```json
{
  "accessToken": "<token>",
  "tokenType": "Bearer",
  "expiresAt": "<UTC timestamp>",
  "user": { "id": 1, "name": "Demo User", "email": "user@example.com" }
}
```

Send `Authorization: Bearer <accessToken>` on all other `/api/**` endpoints. Passwords are stored as BCrypt hashes. The token lifetime is 12 hours.

## API routes

| Route | Operations |
| --- | --- |
| `/api/health` | Health check (public) |
| `/api/auth/register`, `/api/auth/login` | Register and authenticate (public) |
| `/api/products` | List, create; `/{id}` read, update, delete |
| `/api/products/{id}/stock/in`, `/api/products/{id}/stock/out` | Add or remove stock |
| `/api/sales` | List sales and record a sale (stock is reduced atomically) |
| `/api/orders` | List, create, read, and delete orders |
| `/api/orders/{id}/status` | Update order status |
| `/api/customers` | List, create, read, update, and delete customers |
| `/api/suppliers` | List, create, read, update, and delete suppliers |
| `/api/reports/summary` | Product, stock, sales, order, customer, and valuation totals |

The API returns JSON errors with a `message` field. Invalid input returns `400`, missing records return `404`, duplicate or conflicting data returns `409`, and invalid credentials return `401`.

## Verify

```powershell
mvn test
```
