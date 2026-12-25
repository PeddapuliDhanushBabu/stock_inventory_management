# Stoq | Inventory management and demand forecasting

See the [engineering guide](ENGINEERING.md) for the architecture, entity relationships, planning algorithms and measured backtest.

## Interview introduction

Stoq helps a store answer three questions. What is available today? What changed during the month? What should we consider buying next? The app records sales and stock changes, preserves historical balances and produces an Excel report with an explainable demand estimate.

## Portfolio walkthrough

For a two-minute demo open Stoq-AI-Portfolio.html. Start with the two low-stock products and explain how current stock differs from expected demand. In Performance switch between monthly and weekly sales, then choose a date window. In Accuracy compare model error on matched periods. Ask the assistant “What should I restock?” and download the sample spreadsheet. This file uses simulated sales only. For interactive writes use Start-Demo.ps1.

## Demonstration

1. Sign in and open Overview. Compare units on hand with inventory value. The category chart shows the five largest categories by quantity.
2. In Products add a keyboard with 10 units at ₹150 and a reorder level of 8. Use a unique SKU.
3. Record a sale of three units. Show the seven remaining units in Inventory, then try to sell eight. Explain why the server rejects it.
4. Open Reports and download the current month. Find the keyboard. Verify ₹450 revenue, ₹1,050 remaining value and a one-unit shortfall to the reorder level.
5. Explain why the forecast is blank for a new product. Show the regression test with monthly sales of 5, 7 and 9 units. It predicts 11 for the next month. This is a synthetic test, not a measured accuracy claim.

## Architecture

| Layer | Entry points | Responsibility |
| --- | --- | --- |
| React | App.jsx, Insights.jsx | Sign-in, navigation, forms, charts and downloads |
| Spring MVC | ProductController, SaleController | Validate requests, lock the product row, update stock and record the revision in one transaction |
| JPA | StockHistory, RevisionRepository, SaleRepository | Track balances and group sales by product and calendar month |
| Analytics | MonthlyReport, DemandModel | Resolve the last revision before the cutoff and fit a per-product linear trend |
| Export | MonthlyController, StockWorkbook | Serve authenticated Excel files with cached formulas and totals |
| Scheduling | ReportMailer, ReportDelivery | Send attachments over SMTP, remember successful periods and retry failures |

## Design decisions

- The reporting cutoff is midnight at the start of the next month in the server's local timezone. Keep that timezone consistent. Tracking begins with the first captured balance. Direct database edits bypass the history.
- The dashboard uses listed prices. Sales preserve the price at purchase. Neither value represents profit.
- The model fits a straight line to three to six completed calendar months beginning no earlier than the first recorded sale. Months without sales within that window count as zero. Round to whole units and clamp negative forecasts to zero. The current export estimates the current month and deducts sales to date from predicted demand. A completed export estimates the following month.
- Suggested purchase equals remaining expected demand plus the reorder level minus available units, floored at zero. A missing forecast uses only the reorder level. Recommendations never place orders.
- Stockouts can hide demand. Seasonality, promotions and supplier lead times are outside this model. Accuracy tests every eligible completed month using only earlier observations. It compares mean absolute error with the preceding month's net units. Four observed calendar months are needed. No real-world accuracy has been established.
- One running backend handles delivery. A crash after SMTP acceptance but before saving the receipt can cause a duplicate. Multiple replicas would need coordinated scheduling.
- Spring Security validates the account, inventory identifier and session version. Hibernate scopes business queries to each inventory. Warehouse SQL, dashboard caches, scheduled email and live updates use the same account boundary. Password recovery invalidates existing tokens.

## Résumé wording

- Built a React and Spring Boot inventory system with JWT authentication, transactional stock updates and historical reporting backed by JPA.
- Implemented per-product linear regression for monthly sales forecasts, Excel exports with Apache POI and scheduled SMTP reporting with retry handling.
- Tested inventory transactions, workbook calculations, forecast boundaries and simulated delivery failures with JUnit, Mockito and Spring MockMvc.

Use only points you can demonstrate and explain. Live SMTP delivery needs a configured sender.

## Extended demo

1. Open Settings and explain the separate sender connection, email verification and monthly delivery status.
2. Add a customer, then add a product with purchase cost ₹100 and price ₹150. Leave SKU blank to generate one. Copy it into Scanner to look up the item.
3. Sell three units to that customer. Print the invoice. With no other transactions, gross profit is ₹150. Enter a ₹20 transport expense and check the estimated ₹130 profit. A full return restores inventory, reverses revenue and product cost, and leaves the ₹20 expense.
4. Compare supplier quotes and check on-time deliveries. A lower quote can help explain a buying decision, while cost and lead time remain separate considerations.
5. Ask the assistant what to restock. Explain the difference between matching questions using MiniLM sentence embedding similarity and predicting demand with least squares. Ask “Am I making a loss?” followed by “Why?” or “What about last month?” The app calculates results from recorded sales, returns, costs and expenses. For open questions the Windows app sends selected facts and recent conversation to a local Qwen2.5 model. The model cannot change inventory.
6. Open Accuracy. For each past target month, withhold that month, train on the preceding three to six months and compare the estimate to actual net sales. Compare the average absolute error in units with the last-month baseline.

## How to explain the comparison

For each product the evaluation withholds a completed month and trains only on earlier months. Linear regression uses up to six months. Exponential smoothing gives each new observation a weight of 0.4. The random forest uses 48 bootstrap regression trees, three monthly lags, random feature subsets and up to 18 prior months. The baseline repeats the last observation.

Compare all five, including the three-month moving average, only on periods that had at least eight earlier observations. The larger trend-versus-baseline sample also includes earlier periods. Lower mean absolute error means fewer units of average deviation. The monthly Excel projection still uses the transparent linear trend. Results on the synthetic dataset are not a real-world accuracy claim.

## Further engineering decisions

- The inventory service locks a product while transferring units. A movement changes warehouse allocation and writes a transfer log in one transaction. The main balance is derived, so a transfer preserves company-wide inventory.
- Excel and CSV uploads use the same validation path for preview and commit. The server validates the input again when saving. Unique SKUs and a transaction prevent a partially committed batch.
- Spring Cache stores the aggregate dashboard response. The MVC interceptor clears it on successful business writes and signals browsers. The WebSocket carries a change notice. The UI requests business data over authenticated HTTP.
- The local intent classifier can optionally use a language model to identify the requested operation. The model never generates executable database queries. The app calculates the answer from the records already authorised for the user.
- The local deployment assumes a single API instance. Tickets, reset challenges, cache and WebSocket connections are held in memory. Larger installations would need shared state, coordination for scheduled jobs and paginated queries.

## Implementation map

- User management lives in AuthController, SecurityConfig and AccountController.
- Business.jsx handles performance, purchasing and printable invoices. Operations.jsx covers the scanner, alerts, assistant, history, expenses and personal settings. analysis.js contains the local intent classifier and financial calculations.
- Unit cost and customer identity are saved at sale time. Historical transactions without costs prevent a complete profit calculation. Profit uses recorded expenses only. The turnover indicator uses units, with an approximate average based on first tracked and current quantities.
- AutomationController stores preferences. ReportMailer checks hourly and sends the optional stock and expiry digest at most once per normal server day with alerts. A single running instance is assumed.
