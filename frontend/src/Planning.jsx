import { useState, useMemo } from 'react'
import { allocate, scenario, idleStock } from './planning'
import { money, financials } from './analysis'
import { Table } from './Table'
import './planning.css'

const rupees = (n) => (n == null ? 'Unknown' : money(n))
export function Planning({ data }) {
  const { rows, asOf } = data.planning
  const [budget, setBudget] = useState('20000'),
    [days, setDays] = useState(60),
    [view, select] = useState('Purchase plan')
  const [period, month] = useState(data.monthly.report.month),
    [changes, adjust] = useState([0, 0, 0])
  const plan = useMemo(() => allocate(rows, budget), [rows, budget])
  const idle = idleStock(rows, days)
  const risk = [...rows].sort(
    (a, b) => (a.days ?? Infinity) - (b.days ?? Infinity),
  )
  const s = scenario(data, period, ...changes)
  const metrics = [
    ['Purchase plan', money(plan.spent), 'of ' + money(budget) + ' available'],
    ['Idle stock', money(idle.total), 'known cost · ' + days + ' days'],
    [
      'Stock coverage',
      risk.filter((r) => r.days != null && r.days <= 14).length,
      'at risk within 14 days',
    ],
    ['Simulation', rupees(s.projected), 'estimated profit · ' + period],
  ]
  return (
    <div className="planner">
      <div className="planhero">
        <small>DECISION SUPPORT / {asOf}</small>
        <h2>Plan your next move</h2>
        <p>
          Explore a purchase or change an assumption. Your actual records stay
          unchanged.
        </p>
        <div className="choices">
          {metrics.map(([title, value, label]) => (
            <button
              key={title}
              aria-pressed={view === title}
              onClick={() => select(title)}
            >
              {title}
              <strong>{value}</strong>
              <span>{label}</span>
            </button>
          ))}
        </div>
      </div>
      {!rows.length && (
        <p>Add products, costs and sales to see recommendations.</p>
      )}
      {view === 'Purchase plan' && (
        <article>
          <h2>Purchase plan</h2>
          <label>
            Budget in rupees
            <input
              type="number"
              min="0"
              max="1000000000"
              step=".01"
              value={budget}
              onChange={(e) =>
                setBudget(
                  e.target.value === ''
                    ? ''
                    : Math.max(0, Math.min(1e9, Number(e.target.value))),
                )
              }
            />
          </label>
          <progress value={plan.spent} max={Number(budget) || 1} />
          <p>
            {money(plan.remaining)} unspent · {money(plan.profit)} potential
            gross profit if all recommended units sell at list price.
          </p>
          <Table
            head={[
              'Product',
              'On hand',
              'Need',
              'Buy',
              'Cost',
              'Potential gross profit',
            ]}
            rows={plan.items.map((r) => [
              r.name,
              r.stock,
              r.need,
              r.buy,
              money(r.buy * r.cost),
              money(r.buy * (r.price - r.cost)),
            ])}
          />
          <p>
            {plan.exact
              ? 'Whole-unit budget optimization maximizes potential gross profit.'
              : 'Large plan estimated by ranking gross profit per rupee.'}{' '}
            Quantities are capped at remaining forecast demand plus safety stock
            minus stock on hand. Without a forecast only the reorder level is
            used. Shipping and discounts are excluded.
          </p>
          {plan.excluded.length > 0 && (
            <p>
              Review missing costs or nonpositive costs or margins for{' '}
              {plan.excluded.map((r) => r.name).join(', ')}.
            </p>
          )}
        </article>
      )}
      {view === 'Idle stock' && (
        <article>
          <h2>Capital tied up</h2>
          <label>
            Days without a positive sale
            <select value={days} onChange={(e) => setDays(+e.target.value)}>
              {[30, 60, 90].map((d) => (
                <option key={d}>{d}</option>
              ))}
            </select>
          </label>
          <p>
            Measured since the last sale or first observation for unsold items.
            Returns do not reset the clock. {idle.missing} products excluded
            from the total due to missing costs.
          </p>
          <Table
            head={['Product', 'Days idle', 'Units', 'Cost tied up']}
            rows={idle.items.map((r) => [
              r.name,
              r.idle,
              r.stock,
              rupees(r.cost == null ? null : r.stock * r.cost),
            ])}
          />
        </article>
      )}
      {view === 'Stock coverage' && (
        <article>
          <h2>Estimated stock-out dates</h2>
          <p>
            Stock divided by average daily net sales over up to 30 days, rounded
            up. Assumes steady demand and no deliveries. Dates require seven
            observed days, positive demand and a horizon within ten years.
          </p>
          <Table
            head={[
              'Product',
              'On hand',
              'Net units / days',
              'Estimated depletion',
              'Forecast',
              'Reorder explanation',
            ]}
            rows={risk.map((r) => [
              r.name,
              r.stock,
              r.units + ' / ' + r.observed,
              r.stock === 0
                ? 'Out of stock'
                : r.stockOut || 'Insufficient signal',
              r.forecast ?? 'Pending',
              (r.forecast == null ? 0 : Math.max(0, r.forecast - r.sold)) +
                ' remaining + ' +
                r.threshold +
                ' buffer − ' +
                r.stock +
                ' on hand → ' +
                r.need,
            ])}
          />
          <p>
            Forecast uses a linear trend over three to six complete months since
            the first recorded sale. The Accuracy page compares its historical
            errors.
          </p>
        </article>
      )}
      {view === 'Simulation' && (
        <article>
          <h2>What if sales change?</h2>
          <label>
            Base month
            <input
              type="month"
              value={period}
              max={data.monthly.report.month}
              onChange={(e) => {
                if (e.target.value) month(e.target.value)
              }}
            />
          </label>
          {['Selling price', 'Sales volume', 'Unit cost'].map((label, i) => (
            <label key={label}>
              {label} · {changes[i] > 0 ? '+' : ''}
              {changes[i]}%
              <input
                type="range"
                min="-100"
                max="100"
                value={changes[i]}
                onChange={(e) =>
                  adjust(changes.map((v, j) => (i === j ? +e.target.value : v)))
                }
              />
            </label>
          ))}
          <button className="quiet" onClick={() => adjust([0, 0, 0])}>
            Reset assumptions
          </button>
          <h3>
            {s.projected == null
              ? s.missing
                ? 'Missing unit costs'
                : 'No records for this month'
              : money(s.profit) +
                ' → ' +
                money(s.projected) +
                ' · Change ' +
                money(s.projected - s.profit)}
          </h3>
          <p>
            Scales recorded revenue and cost of goods by volume, then applies
            price and cost changes separately. Expenses remain fixed at{' '}
            {money(s.spend)}. Ignores demand elasticity and stock limits.
          </p>
        </article>
      )}
    </div>
  )
}
export function Margins({ sales, products }) {
  const grouped = new Map()
  for (const s of sales) {
    if (!grouped.has(s.productId)) grouped.set(s.productId, [])
    grouped.get(s.productId).push(s)
  }
  const rows = Array.from(grouped, ([id, list]) => ({
    name: products.find((p) => p.id === id)?.name || list[0].productName,
    ...financials(list, []),
  })).sort((a, b) => (a.profit ?? Infinity) - (b.profit ?? Infinity))
  return (
    <>
      <h2>Gross profit by product</h2>
      <p>
        Selected interval · includes returns and historical unit costs. Store
        expenses are shared.
      </p>
      <Table
        head={[
          'Product',
          'Net sales',
          'Cost of goods',
          'Gross profit',
          'Margin',
        ]}
        rows={rows.map((r) => [
          r.name,
          money(r.revenue),
          r.missing ? 'Unknown' : money(r.cost),
          rupees(r.profit),
          r.revenue > 0 && !r.missing
            ? ((100 * r.profit) / r.revenue).toFixed(1) + '%'
            : '—',
        ])}
      />
    </>
  )
}
