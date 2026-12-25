# Stoq AI · Inventory planning and business analytics

## Demonstrate the project

Open the standalone HTML for a simulated, read-only tour. The accompanying silent MP4 shows the same dataset. For real writes, use the separate in-memory demo described in README.md. Never use real personal details in the demo.

1. Open Planning and change the budget from ₹20,000 to ₹8,000. Explain why spending the whole budget is optional. In the December 2026 synthetic example, the ₹20,000 plan spends ₹19,986.02 for a potential gross profit of ₹8,722.98. This assumes all selected units sell at the listed prices.
2. Open Stock coverage. Compare the estimated depletion date with the reorder quantity. One measures recent sales velocity. The other uses the calendar-month forecast and safety stock.
3. In Simulation reduce volume by 20%. Discuss how fixed expenses affect profit. The sliders never write orders or change prices.
4. In Assistant ask “What can I buy with ₹20,000?”, “What about ₹8,000?”, “What if costs rise 10%?” and “లాభం ఎంత”. Use Performance to cross-check results.
5. In Accuracy compare forecasting errors. In a full demo, register another disposable account and show that it opens with empty stock.

## Architecture

```mermaid
flowchart LR
 Browser[React and TypeScript] -->|JWT| API[Spring Security and REST]
 API --> Scope[Authenticated inventory identifier]
 Scope --> JPA[Hibernate tenant filtering]
 Scope --> JDBC[Scoped warehouse queries]
 JPA --> DB[(H2 locally or MySQL)]
 JDBC --> DB
 API --> Intent[MiniLM routing]
 Intent --> Tools[Read-only planning and reports]
 Tools --> JPA
 Browser --> Calc[Budget optimization and simulations]
 API -->|Selected facts and recent turns| Model[Qwen on loopback]
 Jobs[Hourly scheduler] --> Scope
 Jobs --> Excel[Apache POI workbook]
 Excel --> SMTP[Configured email sender]
 DB --> Backup[Local daily H2 archive]
```

## Logical relationships

```mermaid
erDiagram
 ACCOUNT ||--|| WORKSPACE : owns
 WORKSPACE ||--o{ PRODUCT : contains
 WORKSPACE ||--o{ CUSTOMER : serves
 WORKSPACE ||--o{ SUPPLIER : tracks
 WORKSPACE ||--o{ EXPENSE : records
 WORKSPACE ||--o{ WAREHOUSE : manages
 PRODUCT ||--o{ STOCK_REVISION : changes
 PRODUCT ||--o{ SALE : sold
 CUSTOMER o|--o{ SALE : purchases
 PRODUCT ||--o{ QUOTE : priced
 SUPPLIER ||--o{ QUOTE : offers
 WAREHOUSE ||--o{ ALLOCATION : stores
 PRODUCT ||--o{ ALLOCATION : split
 WORKSPACE ||--o{ REPORT_DELIVERY : receives
```

Workspace is a logical scope derived from the account. Zero is reserved for the migrated original inventory or the synthetic demo. Some historical names are snapshots. This diagram describes business relationships and does not imply that every link has a physical foreign key.

## Decision rules

- **Budget.** The optimizer works in paise, splits bounded quantities into batches and discards states that cost more for no additional profit. After 120,000 state visits it switches to a labeled return-per-rupee heuristic. Quantities never exceed the reorder need. An item with unknown cost, nonpositive cost or nonpositive gross margin is excluded. This objective ignores lead times, order minimums and lost sales.
- **Idle inventory.** The 30, 60 and 90 day filters use the last positive sale or the first observation for an unsold item. Stock cost excludes rows with unknown unit cost. The calculation cannot prove that every unit in a replenished batch is old.
- **Stock coverage.** Estimate days as the ceiling of units on hand times observed days divided by net units sold. Look back up to 30 days. Require seven days of history and positive demand for a date. Zero stock is flagged immediately.
- **Financials.** Gross profit uses transaction-time costs including returns. The store result subtracts operating expenses once. Shared expenses are not allocated to products. Scenarios scale units sold and per-unit economics independently while holding product mix and expenses fixed.
- **Suppliers.** The reliability score is the percentage of delivered or overdue quotes received by the promised date. Pending orders that are still within the promised period are excluded. Compare sample counts before interpreting scores.
- **AI.** MiniLM and explicit phrases route questions to a fixed set of read-only functions. The backend scopes retrieval and computes stock signals. The browser runs the same budget and simulation calculations as Planning. Qwen helps explain selected records. Numeric checks do not verify every interpretation. No model receives direct SQL or write access. Hindi and Telugu support common stock, sales, expenses and profit questions through localized rules. Open-ended assistance is strongest in English. Dictation requires a browser with on-device speech recognition, microphone permission and a compatible installed language pack.

## Reproducible backtest

The December 2026 synthetic portfolio has eight products, 120 rolling evaluations and 80 matching product-months with sufficient history for every model. Each test trains only on months before its target. These results describe the bundled sample and can change when it is regenerated.

| Model | MAE in units | RMSE in units | WAPE |
| --- | ---: | ---: | ---: |
| Exponential smoothing | 2.39 | 3.85 | 16.7% |
| Three-month moving average | 2.46 | 3.96 | 17.2% |
| Previous month | 2.49 | 3.81 | 17.4% |
| Random forest | 2.70 | 4.23 | 18.9% |
| Linear trend | 2.71 | 4.00 | 19.0% |

Smoothing minimizes average absolute error on this sample. The previous-month baseline minimizes squared error. The monthly workbook retains its existing linear forecast for consistency. Never claim a real-world improvement from simulated records. Test on genuine sales histories with stock-out periods identified before choosing a production model.

## Local verification and recovery

- The API exposes documentation at [Swagger UI](http://127.0.0.1:8080/swagger-ui/index.html). Use a disposable demo login when showing protected operations. GET /api/planning returns the authenticated account's current planning snapshot.
- New passphrases require 12–64 characters and at most 72 UTF-8 bytes. Failed login attempts are limited per email in memory. Settings can revoke all sessions. The local launcher rotates signing keys on restart.
- By default users can create an inventory without a sender. The app takes them to Settings for verification. For mandatory verification before registration, stop the API and run `./Start-With-Mail.ps1 -AccountMail`. Enter the sender app password in the local prompt. This opts the configured sender into sending signup and recovery codes to other accounts during that process. Each user's inventory reports remain separate. A new account cannot receive reset codes until a sender is available.
- The Windows local API checks 20 seconds after startup and hourly for a daily backup. It retains the latest 14 archives in `%LOCALAPPDATA%\Stoq\backups`. These archives contain the entire local database including all accounts and password hashes. They are unencrypted and should remain private. A same-disk copy cannot protect against disk loss.
- For a test extraction, run `./Restore-Stoq.ps1 -Date YYYY-MM-DD` with a real archive date. Only a separate copy is created. To replace the entire local database, stop the API first and add `-Apply`. This affects every inventory, including authentication and report history. It retains the current database as a separate file. Restart and validate the restored records before resuming mail. Backups do not contain saved Windows Gmail credentials. MySQL needs its own backup process.
- Build the web application using `npm.cmd run build` in frontend. To try the installable build locally, stop the development frontend and run `npm.cmd exec -- vite preview --host 127.0.0.1 --port 5173 --strictPort` there with the API running. Open the site and use the browser's install option if offered. The service worker caches static assets only. Authentication, data and writes require the live API. Development mode and standalone HTML do not register this worker.

## Before public deployment

Keep the app local until mail delivery, HTTPS, cross-account authorization, backup access, rate limits across replicas, data retention and recovery have been reviewed. The local assistant and mail scheduler assume one server instance. Large inventories should use server-side pagination and aggregation. Validate latency and concurrent sales under realistic workloads. Collect feedback from real inventory operators before claiming usability or business impact.
