import { useState } from 'react'
import { Margins } from './Planning.jsx'
import { supplierRating } from './planning'
import { Table } from './Table'
import { lazy, Suspense } from 'react'
const Trend = lazy(() => import('./Trend'))
function SalesChart({ values }) {
  return values.length > 1 ? (
    <Suspense fallback={<p>Loading chart…</p>}>
      <Trend values={values} />
    </Suspense>
  ) : null
}
import { money, financials, localDay, sum } from './analysis'

export function Purchasing({ data, save, busy }) {
  const { products, suppliers, quotes } = data
  const [id, choose] = useState('')
  const options = suppliers.filter((s) => s.status === 'Active')
  const rows = quotes
    .filter((q) => q.productId === Number(id))
    .sort((a, b) => b.id - a.id)
  const latest = [
    ...new Map([...rows].reverse().map((r) => [r.supplierId, r])).values(),
  ]
  const best = latest
    .filter((q) => options.some((s) => s.id === q.supplierId))
    .sort((a, b) => a.cost - b.cost)[0]
  const vendor = (id) =>
    suppliers.find((s) => s.id === id)?.name ?? 'Removed supplier'
  const rate = (id) => {
    const done = quotes.filter((q) => q.supplierId === id && q.delivered)
    return done.length
      ? done.filter((q) => q.delivered <= q.dueDate).length +
          ' / ' +
          done.length
      : '—'
  }
  return (
    <>
      <form
        onSubmit={(e) => {
          e.preventDefault()
          save('quotes', Object.fromEntries(new FormData(e.target)))
        }}
      >
        <label>
          Product
          <select
            name="productId"
            value={id}
            required
            onChange={(e) => choose(e.target.value)}
          >
            <option value="">Choose product</option>
            {products.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name} · {p.sku}
              </option>
            ))}
          </select>
        </label>
        <label>
          Active supplier
          <select name="supplierId" required>
            <option value="">Choose supplier</option>
            {options.map((s) => (
              <option key={s.id} value={s.id}>
                {s.name}
              </option>
            ))}
          </select>
        </label>
        <label>
          Quoted unit cost
          <input required type="number" step=".01" min=".01" name="cost" />
        </label>
        <label>
          Promised date
          <input type="date" name="dueDate" required />
        </label>
        <button disabled={busy}>Record quote</button>
      </form>
      {best && (
        <article>
          <h3>Lowest current offer</h3>
          {vendor(best.supplierId)} · {money(best.cost)} per unit, comparing the
          latest quote from each active supplier.
        </article>
      )}
      <h2>Supplier reliability</h2>
      <p>
        Share of delivered or overdue orders received on time. Pending orders
        before their due date are excluded.
      </p>
      <Table
        head={['Supplier', 'Eligible orders', 'On-time score']}
        rows={suppliers.map((v) => {
          const rating = supplierRating(quotes, v.id, localDay())
          return [
            v.name,
            rating.count,
            rating.score == null
              ? 'Awaiting delivery'
              : rating.score + ' / 100',
          ]
        })}
      />
      <p>
        On-time counts include all received deliveries per supplier. Record
        stock separately in Inventory.
      </p>
      <Table
        head={['Supplier', 'Unit cost', 'Promised', 'Received', 'On time']}
        rows={rows.map((r) => [
          vendor(r.supplierId),
          money(r.cost),
          r.dueDate,
          r.delivered || (
            <button
              disabled={busy}
              onClick={() => save('quotes/' + r.id, undefined, 'PATCH')}
            >
              Received today
            </button>
          ),
          rate(r.supplierId),
        ])}
      />
    </>
  )
}

export function Performance({ data }) {
  const { products, history, monthly } = data
  const [from, setFrom] = useState(''),
    [to, setTo] = useState('')
  const within = (d) =>
    (!from || d.slice(0, 10) >= from) && (!to || d.slice(0, 10) <= to)
  const sales = data.sales.filter((s) => within(s.soldAt))
  const expenses = data.expenses.filter((e) => within(e.incurred))
  const [period, select] = useState('Monthly')
  function group(day) {
    if (period === 'Monthly') return day.slice(0, 7)
    if (period === 'Daily') return day.slice(0, 10)
    const d = new Date(day.slice(0, 10) + 'T12:00:00')
    d.setDate(d.getDate() - ((d.getDay() + 6) % 7))
    return localDay(d)
  }
  const buckets = new Map()
  for (const s of sales) {
    const k = group(s.soldAt)
    buckets.set(k, (buckets.get(k) ?? 0) + s.totalAmount)
  }
  const chart = [...buckets].sort(([a], [b]) => b.localeCompare(a)).slice(0, 10)
  const peak = Math.max(1, ...chart.map(([, v]) => Math.abs(v)))
  const sums = financials(sales, expenses)
  const opening = new Map()
  for (const r of [...history].reverse())
    if (!opening.has(r.productId)) opening.set(r.productId, r.quantity)
  const month = monthly.report.month
  const start = new Date(month + '-01T12:00:00')
  const prev = localDay(
    new Date(start.getFullYear(), start.getMonth() - 1, 1),
  ).slice(0, 7)
  const revenue = (m) =>
    sum(
      sales.filter((s) => s.soldAt.startsWith(m)),
      (s) => s.totalAmount,
    )
  const previous = revenue(prev)
  const rank = products
    .map((p) => {
      const transactions = data.sales.filter((s) => s.productId === p.id)
      const units = sum(transactions, (s) => s.quantity)
      const recent = sum(
        transactions.filter(
          (s) => Date.parse(s.soldAt) >= Date.now() - 90 * 86400000,
        ),
        (s) => s.quantity,
      )
      const avg = ((opening.get(p.id) ?? p.quantity) + p.quantity) / 2
      const trend = monthly.report.lines.find((l) => l.sku === p.sku)
      const excess =
        trend?.forecast != null &&
        p.quantity > 2 * trend.forecast + p.reorderLevel
      const old = history.some(
        (r) =>
          r.productId === p.id &&
          Date.parse(r.time) <= Date.now() - 90 * 86400000,
      )
      const state = !p.quantity
        ? 'Out of stock'
        : old && recent <= 0
          ? 'No net sales in 90 days'
          : excess
            ? 'Overstock'
            : old && recent <= 2
              ? 'Slow moving'
              : '—'
      return [
        p.name,
        units,
        money(sum(transactions, (s) => s.totalAmount)),
        avg ? (units / avg).toFixed(2) + '×' : '—',
        state,
      ]
    })
    .sort((a, b) => b[1] - a[1])
  return (
    <>
      <div className="range">
        <label>
          Sales and expenses from
          <input
            type="date"
            value={from}
            max={to || undefined}
            onChange={(e) => setFrom(e.target.value)}
          />
        </label>
        <label>
          Through
          <input
            type="date"
            min={from || undefined}
            value={to}
            onChange={(e) => setTo(e.target.value)}
          />
        </label>
        <button
          className="quiet"
          onClick={() => {
            setFrom('')
            setTo('')
          }}
        >
          Clear dates
        </button>
      </div>
      <section>
        {[
          ['Net sales', sums.revenue],
          ['Cost of goods', sums.missing ? null : sums.cost],
          ['Expenses', sums.spend],
          ['Profit / loss', sums.profit],
        ].map(([k, v]) => (
          <article key={k}>
            {k}
            <b>{v == null ? 'Incomplete' : money(v)}</b>
            <span>{from || to ? 'Selected dates' : 'All time'}</span>
          </article>
        ))}
      </section>
      <p>
        {sums.missing
          ? sums.missing +
            ' transactions lack a cost snapshot. Profit is unavailable.'
          : 'Net margin · ' +
            (sums.revenue > 0
              ? ((100 * sums.profit) / sums.revenue).toFixed(1) + '%'
              : 'Unavailable') +
            ' · Based on recorded costs and expenses.'}
      </p>
      <article>
        <h3>Net sales · latest active periods</h3>
        {['Daily', 'Weekly', 'Monthly'].map((k) => (
          <button
            className={period === k ? '' : 'quiet'}
            key={k}
            onClick={() => select(k)}
          >
            {k}
          </button>
        ))}
        <SalesChart values={chart} />
        {chart.map(([k, v]) => (
          <div className="bar revenue" key={k}>
            <span>{k}</span>
            <div>
              <i
                style={{
                  width: (100 * Math.abs(v)) / peak + '%',
                  background: v < 0 ? '#b64725' : undefined,
                }}
              />
            </div>
            {money(v)}
          </div>
        ))}
        {!chart.length && <p>Record a sale to see trends.</p>}
        <p>
          {!from && !to && (
            <>
              Month to date {money(revenue(month))} · Prior full month{' '}
              {money(previous)}{' '}
              {previous > 0 &&
                ' · Change ' +
                  ((revenue(month) / previous - 1) * 100).toFixed(1) +
                  '%'}
            </>
          )}
        </p>
      </article>
      <Margins products={products} sales={sales} />
      <h2>Product performance</h2>
      <p>
        Ranked by lifetime net units sold. Unit turnover uses the average of
        first tracked and current stock. Overstock means more than twice
        predicted demand plus the reorder level.
      </p>
      <Table
        head={['Product', 'Units sold', 'Revenue', 'Unit turnover', 'Review']}
        rows={rank}
      />
      <h2>Recent transactions</h2>
      <Table
        head={['Date', 'Item', 'Units', 'Amount']}
        rows={sales
          .slice(0, 10)
          .map((s) => [
            s.soldAt.slice(0, 10),
            s.productName,
            s.quantity,
            money(s.totalAmount),
          ])}
      />
    </>
  )
}

export function Invoice({ sale, close, owner }) {
  return (
    <div
      className="invoice"
      role="dialog"
      aria-label="Printable invoice"
      aria-modal="true"
    >
      <article>
        <h2>
          {sale.reversalOf ? 'Credit note' : 'Invoice'} #{sale.id}
        </h2>
        <p>
          Issued by {owner} · {new Date(sale.soldAt).toLocaleString()}
          <br />
          Billed to {sale.customerName || 'Walk-in customer'}
        </p>
        <Table
          head={['Item', 'Units', 'Unit price', 'Total']}
          rows={[
            [
              sale.productName,
              sale.quantity,
              money(sale.unitPrice),
              money(sale.totalAmount),
            ],
          ]}
        />
        <div className="due">
          {sale.reversalOf ? 'Credit' : 'Total'} ·{' '}
          {money(Math.abs(sale.totalAmount))}
        </div>
        <p>
          {sale.reversalOf
            ? 'Original invoice #' + sale.reversalOf
            : 'All amounts in INR'}
        </p>
        <p>{sale.note}</p>
        <button onClick={() => window.print()}>Print / Save PDF</button>
        <button className="quiet" onClick={close}>
          Close
        </button>
      </article>
    </div>
  )
}
