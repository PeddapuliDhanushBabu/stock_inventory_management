import { useState } from 'react'
import {
  FiBox,
  FiGrid,
  FiLayers,
  FiShoppingBag,
  FiTrendingUp,
  FiUsers,
  FiTruck,
  FiBarChart2,
  FiDownload,
  FiAlertCircle,
  FiPackage,
} from 'react-icons/fi'

export const icons = {
  Overview: FiGrid,
  Products: FiBox,
  Inventory: FiLayers,
  Sales: FiTrendingUp,
  Orders: FiShoppingBag,
  Customers: FiUsers,
  Suppliers: FiTruck,
  Analytics: FiBarChart2,
}

export function Brand() {
  return (
    <strong className="brand">
      <FiPackage />
      stoq<span>.</span>
    </strong>
  )
}

export function Welcome() {
  return (
    <div className="welcome">
      <Brand />
      <div>
        <small>INVENTORY MANAGEMENT</small>
        <h2>
          Know what’s in stock.
          <br />
          Plan what’s next.
        </h2>
        <p>
          Track sales, spot shortages and prepare your monthly stock report in
          one place.
        </p>
      </div>
      <svg viewBox="0 0 490 260" aria-hidden="true">
        <defs>
          <g
            id="parcel"
            stroke="#132f35"
            strokeWidth="3"
            strokeLinejoin="round"
          >
            <path fill="#abedcc" d="M0 35 65 0 130 35 65 70Z" />
            <path fill="#68cfad" d="M0 35 65 70V140L0 105Z" />
            <path fill="#289889" d="M65 70 130 35V105L65 140Z" />
            <path
              fill="#fff3cf"
              stroke="none"
              d="M26 21 39 14 104 49V74L91 81V56Z"
            />
            <path stroke="white" strokeWidth="4" d="M10 82 36 96M10 91 25 99" />
          </g>
        </defs>
        <path d="M15 150 236 32 470 156 270 258H211Z" fill="#215259" />
        <use href="#parcel" x="160" y="40" />
        <use href="#parcel" x="84" y="81" />
        <use href="#parcel" x="235" y="81" />
        <use href="#parcel" x="160" y="118" />
        <use href="#parcel" x="160" y="3" />
        <path
          d="M343 64 383 29 406 42 453 4M425 4H453V32"
          fill="none"
          stroke="#ffc571"
          strokeWidth="6"
          strokeLinecap="round"
        />
      </svg>
    </div>
  )
}

export function Metrics({ data, money }) {
  const { rows, extra } = data
  const total = rows.reduce((s, p) => s + p.quantity, 0)
  const categories = new Map()
  for (const item of rows) {
    const group = item.category || 'Other'
    categories.set(group, (categories.get(group) || 0) + item.quantity)
  }
  const groups = [...categories].sort((a, b) => b[1] - a[1]).slice(0, 5)
  const good = rows.length - extra.lowStockCount
  const percent = rows.length ? Math.round((100 * good) / rows.length) : 0
  return (
    <>
      <section>
        {[
          [
            'Inventory value',
            money(extra.inventoryValue),
            FiBox,
            'At listed prices',
          ],
          ['Units on hand', total, FiLayers, rows.length + ' products'],
          [
            'Sales revenue',
            money(extra.salesRevenue),
            FiTrendingUp,
            extra.salesCount + ' sales · all time',
          ],
          [
            'Low stock',
            extra.lowStockCount,
            FiAlertCircle,
            'At or below reorder level',
          ],
        ].map(([name, value, Icon, hint]) => (
          <article key={name}>
            <Icon />
            {name}
            <b>{value}</b>
            <span>{hint}</span>
          </article>
        ))}
      </section>
      <div className="charts">
        <article>
          <h3>Units by category</h3>
          {!groups.length && 'Add products to see your stock mix.'}
          {groups.map(([name, n]) => (
            <div className="bar" key={name}>
              <span>{name}</span>
              <div>
                <i
                  style={{ width: (100 * n) / Math.max(1, groups[0][1]) + '%' }}
                />
              </div>
              {n}
            </div>
          ))}
        </article>
        <article>
          <h3>Stock health</h3>
          <div className="health">
            <div className="ring" style={{ '--share': percent + '%' }}>
              <b>{rows.length ? percent + '%' : '—'}</b>
            </div>
            <div>
              <p>
                Above threshold <b>{good}</b>
              </p>
              <p>
                Low stock <b>{extra.lowStockCount}</b>
              </p>
            </div>
          </div>
        </article>
      </div>
    </>
  )
}

export function Reports({ monthly, token }) {
  const { report, email, first, lastSent } = monthly
  const [month, select] = useState(report.month)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  async function download(e) {
    e.preventDefault()
    setLoading(true)
    setError('')
    try {
      const res = await fetch('/api/reports/monthly/' + month + '/stock.xlsx', {
        headers: { Authorization: 'Bearer ' + token },
      })
      if (res.status === 401) window.dispatchEvent(new Event('expired'))
      if (!res.ok)
        throw Error('Report unavailable. Check the month and try again.')
      const href = URL.createObjectURL(await res.blob())
      const a = document.createElement('a')
      a.href = href
      a.download = 'stock-' + month + '.xlsx'
      a.click()
      setTimeout(() => URL.revokeObjectURL(href), 30000)
    } catch (err) {
      setError(err.message)
    } finally {
      setLoading(false)
    }
  }
  const lines = [...report.lines].sort((a, b) => b.order - a.order)
  return (
    <>
      <form className="delivery" onSubmit={download}>
        <div>
          <h3>Monthly stock report</h3>
          <p>
            {email} · Last sent period {lastSent}
          </p>
          <span>First day of each month after 08:00 server time</span>
        </div>
        <label>
          Export month
          <input
            type="month"
            min={first}
            max={report.month}
            required
            value={month}
            onChange={(e) => select(e.target.value)}
          />
        </label>
        <button disabled={loading}>
          <FiDownload /> {loading ? 'Preparing…' : 'Download Excel'}
        </button>
      </form>
      {error && <p role="alert">{error}</p>}
      <h2>Demand forecast · {report.target}</h2>
      <p>
        Linear regression uses three to six completed months of sales. With less
        history, buy suggestions only restore the reorder level.
      </p>
      <div className="records">
        <table>
          <thead>
            <tr>
              {[
                'Product',
                'On hand',
                'Sold this month',
                'Predicted units',
                'Suggested purchase',
              ].map((x) => (
                <th key={x}>{x}</th>
              ))}
            </tr>
          </thead>
          <tbody>
            {lines.map((p) => (
              <tr key={p.sku}>
                <td>
                  {p.name} · {p.sku}
                </td>
                <td>{p.stock}</td>
                <td>{p.sold}</td>
                <td>{p.forecast ?? 'Collecting history'}</td>
                <td className={p.order ? 'low' : ''}>{p.order} units</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  )
}
