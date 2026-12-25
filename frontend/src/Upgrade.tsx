import { useState, useEffect, type FormEvent } from 'react'
import { FiMoon, FiSun, FiRadio, FiUploadCloud } from 'react-icons/fi'

type Api = (
  path: string,
  token: string | null,
  method?: string,
  body?: unknown,
) => Promise<any>
type Product = {
  id: number
  name: string
  sku: string
  quantity: number
  price: number
}
type Location = { id: number; label: string }
type Store = {
  sites: Location[]
  balances: { warehouseId: number; productId: number; units: number }[]
  moves: {
    sku: string
    origin: string
    target: string
    units: number
    time: string
  }[]
}

export function Warehouses({
  store,
  products,
  save,
  busy,
}: {
  store: Store
  products: Product[]
  save: (path: string, body: unknown) => Promise<boolean>
  busy: boolean
}) {
  const [query, filter] = useState('')
  const [chosen, choose] = useState(0)
  const balance = (id: number, product: Product) => {
    const assigned = store.balances.filter((b) => b.productId === product.id)
    return id
      ? (assigned.find((b) => b.warehouseId === id)?.units ?? 0)
      : product.quantity - assigned.reduce((a, b) => a + b.units, 0)
  }
  const submit = (path: string) => async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault()
    const form = e.currentTarget
    if (await save('warehouses' + path, Object.fromEntries(new FormData(form))))
      form.reset()
  }
  return (
    <>
      <p>
        Sales, receipts and returns use Main. Transfers change the location of
        stock and preserve the total.
      </p>
      <form onSubmit={submit('')}>
        <label>
          Warehouse name
          <input
            required
            maxLength={100}
            name="name"
            placeholder="North depot"
          />
        </label>
        <button disabled={busy}>Add location</button>
      </form>
      {store.sites.length > 1 && (
        <form onSubmit={submit('/transfer')}>
          <label>
            Product
            <select name="productId" required>
              <option value="">Choose product</option>
              {products.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name} · {balance(chosen, p)} available
                </option>
              ))}
            </select>
          </label>
          <label>
            From
            <select
              name="origin"
              value={chosen}
              onChange={(e) => choose(+e.target.value)}
            >
              {store.sites.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.label}
                </option>
              ))}
            </select>
          </label>
          <label>
            To
            <select name="target" required>
              {store.sites
                .filter((s) => s.id !== chosen)
                .map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.label}
                  </option>
                ))}
            </select>
          </label>
          <label>
            Units
            <input type="number" required name="units" min={1} />
          </label>
          <button disabled={busy}>Transfer units</button>
        </form>
      )}
      <input
        type="search"
        placeholder="Search name or SKU"
        aria-label="Filter stock"
        value={query}
        onChange={(e) => filter(e.target.value)}
      />
      <div className="records">
        <table>
          <thead>
            <tr>
              <th>Product</th>
              {store.sites.map((s) => (
                <th key={s.id}>{s.label}</th>
              ))}
              <th>Total units</th>
            </tr>
          </thead>
          <tbody>
            {products
              .filter((p) =>
                (p.name + ' ' + p.sku)
                  .toLowerCase()
                  .includes(query.toLowerCase()),
              )
              .map((p) => (
                <tr key={p.id}>
                  <td>
                    {p.name} · {p.sku}
                  </td>
                  {store.sites.map((s) => (
                    <td key={s.id}>{balance(s.id, p)}</td>
                  ))}
                  <td>{p.quantity}</td>
                </tr>
              ))}
          </tbody>
        </table>
      </div>
      <h2>Transfer history</h2>
      {store.moves.length ? (
        store.moves.map((m, i) => (
          <p key={i}>
            {m.time} · {m.sku} · {m.units} units · {m.origin} → {m.target}
          </p>
        ))
      ) : (
        <p>No transfers yet.</p>
      )}
    </>
  )
}

const sample =
  'sku,name,category,price,unitCost,quantity,reorderLevel,expiryDate\nDEMO-01,Desk organiser,Office,350,210,20,5,\n'
export function BulkImport({ token }: { token: string }) {
  const [file, pick] = useState<File>(),
    [preview, set] = useState<Product[]>([]),
    [message, note] = useState(''),
    [busy, lock] = useState(false)
  async function upload(commit: boolean) {
    if (!file || busy) return
    lock(true)
    note('')
    try {
      const body = new FormData()
      body.set('file', file)
      const response = await fetch('/api/import?commit=' + commit, {
        method: 'POST',
        headers: { Authorization: 'Bearer ' + token },
        body,
      })
      const rows = await response.json()
      if (!response.ok)
        throw Error(rows.message || 'Check the file size and format')
      set(commit ? [] : rows)
      note(
        commit
          ? rows.length + ' products added to Main.'
          : rows.length + ' validated products. Review before importing.',
      )
      if (commit) pick(undefined)
    } catch (error) {
      note((error as Error).message)
      set([])
    } finally {
      lock(false)
    }
  }
  return (
    <article>
      <h3>
        <FiUploadCloud /> Import products
      </h3>
      <p>
        Use the first sheet of an Excel workbook or a UTF-8 CSV. Up to 1,000 new
        products and 3 MB. A duplicate SKU or invalid row cancels the entire
        batch.
      </p>
      <a
        href={'data:text/csv;charset=utf-8,' + encodeURIComponent(sample)}
        download="stoq-products.csv"
      >
        Download sample CSV
      </a>
      <input
        onClick={(e) => {
          e.currentTarget.value = ''
        }}
        type="file"
        aria-label="Product file"
        accept=".xlsx,.csv"
        disabled={busy}
        onChange={(e) => {
          pick(e.target.files?.[0])
          set([])
          note('')
        }}
      />
      {file && <p>{file.name}</p>}
      <button disabled={!file || busy} onClick={() => upload(false)}>
        Validate file
      </button>
      {preview.length > 0 && (
        <button disabled={busy} onClick={() => upload(true)}>
          Import {preview.length} products
        </button>
      )}
      <p role="status">{message}</p>
      {preview.length > 0 && (
        <div className="records preview">
          <table>
            <thead>
              <tr>
                <th>SKU</th>
                <th>Name</th>
                <th>Units</th>
                <th>Price</th>
              </tr>
            </thead>
            <tbody>
              {preview.map((p) => (
                <tr key={p.sku}>
                  <td>{p.sku}</td>
                  <td>{p.name}</td>
                  <td>{p.quantity}</td>
                  <td>{p.price}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </article>
  )
}

export function AccountHelp({ api, back }: { api: Api; back: () => void }) {
  const purpose = 'RESET'
  const [email, address] = useState(''),
    [sent, next] = useState(false),
    [message, note] = useState(''),
    [busy, lock] = useState(false)
  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    lock(true)
    const fields = Object.fromEntries(new FormData(e.currentTarget))
    try {
      const result = await api(
        'auth/email/' + (sent ? 'confirm' : 'request'),
        null,
        'POST',
        { email, purpose, ...fields },
      )
      note(result.message)
      next(!sent)
    } catch (err) {
      note((err as Error).message)
    } finally {
      lock(false)
    }
  }
  return (
    <form onSubmit={submit}>
      <h1>Forgot password?</h1>
      <p>Enter your email to receive a one-time reset code.</p>
      <label>
        Email
        <input
          type="email"
          required
          disabled={sent}
          value={email}
          onChange={(e) => address(e.target.value)}
        />
      </label>
      {sent && (
        <>
          <label>
            Email code
            <input required name="code" autoComplete="one-time-code" />
          </label>
          {purpose === 'RESET' && (
            <label>
              New password
              <input
                type="password"
                required
                minLength={12}
                maxLength={64}
                name="password"
                autoComplete="new-password"
              />
            </label>
          )}
        </>
      )}
      <p role="status">{message}</p>
      <button disabled={busy}>{sent ? 'Confirm' : 'Request code'}</button>
      <button type="button" className="quiet" onClick={back}>
        Back to sign in
      </button>
    </form>
  )
}

export function LiveTools({
  api,
  token,
  open,
}: {
  api: Api
  token: string
  open: () => void
}) {
  const [dark, theme] = useState(
      () => localStorage.getItem('stoq-theme') === 'dark',
    ),
    [online, connect] = useState(false),
    [notice, show] = useState(false)
  useEffect(() => {
    document.documentElement.dataset.theme = dark ? 'dark' : 'light'
    localStorage.setItem('stoq-theme', dark ? 'dark' : 'light')
  }, [dark])
  useEffect(() => {
    let active = true,
      socket: WebSocket | undefined,
      timer: number
    const retry = () => {
      if (active) {
        connect(false)
        timer = window.setTimeout(start, 8000)
      }
    }
    async function start() {
      try {
        const { ticket } = await api('updates/ticket', token, 'POST')
        if (!active) return
        const ws = new WebSocket(
          (location.protocol === 'https:' ? 'wss:' : 'ws:') +
            '//' +
            location.host +
            '/live',
        )
        socket = ws
        ws.onopen = () => {
          ws.send(ticket)
          connect(true)
        }
        ws.onmessage = () => {
          show(true)
          window.dispatchEvent(new Event('inventory-change'))
        }
        ws.onclose = retry
      } catch {
        retry()
      }
    }
    start()
    return () => {
      active = false
      clearTimeout(timer)
      socket?.close()
    }
  }, [api, token])
  return (
    <div className="utilities">
      <button
        title="Toggle color theme"
        aria-label="Toggle color theme"
        onClick={() => theme(!dark)}
      >
        {dark ? <FiSun /> : <FiMoon />}
      </button>
      <button
        title="Open notifications"
        onClick={() => {
          show(false)
          open()
        }}
      >
        <FiRadio />
        {notice ? 'Updated' : online ? 'Live' : 'Offline'}
      </button>
    </div>
  )
}

type Result = {
  predicted: number
  actual: number
  baseline: number
  forest: number | null
  smoothed: number
  moving: number
}
export function Leaderboard({ rows }: { rows: Result[] }) {
  const full = rows.filter((r) => r.forest != null)
  const set = full.length ? full : rows
  if (!set.length) return null
  const volume = set.reduce((a, r) => a + Math.abs(r.actual), 0)
  const stats = (
    ['predicted', 'moving', 'smoothed', 'forest', 'baseline'] as const
  )
    .filter((k) => k !== 'forest' || full.length)
    .map((k) => {
      const diffs = set.map((r) => Math.abs(r.actual - r[k]!))
      const abs = diffs.reduce((a, b) => a + b, 0)
      return {
        name: {
          predicted: 'Linear trend',
          moving: '3-month average',
          smoothed: 'Exponential smoothing',
          forest: 'Random forest',
          baseline: 'Previous month',
        }[k],
        mae: abs / set.length,
        rmse: Math.sqrt(diffs.reduce((a, b) => a + b * b, 0) / set.length),
        wape: volume ? ((100 * abs) / volume).toFixed(1) + '%' : '—',
      }
    })
    .sort((a, b) => a.mae - b.mae)
  return (
    <>
      <h2>Forecast backtest</h2>
      <p>
        Lowest mean absolute error on {set.length} matched product-months ·{' '}
        {stats[0].name}. Reports use linear trend.{' '}
        {full.length ? '' : 'Random forest needs eight earlier months.'}
      </p>
      <div className="records">
        <table>
          <thead>
            <tr>
              <th>Model</th>
              <th>MAE · units</th>
              <th>RMSE · units</th>
              <th>WAPE</th>
            </tr>
          </thead>
          <tbody>
            {stats.map((s) => (
              <tr key={s.name}>
                <td>{s.name}</td>
                <td>{s.mae.toFixed(2)}</td>
                <td>{s.rmse.toFixed(2)}</td>
                <td>{s.wape}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <p>
        MAE averages absolute errors. RMSE gives larger misses more weight. WAPE
        divides total absolute error by total absolute demand and is undefined
        at zero demand.
      </p>
    </>
  )
}
