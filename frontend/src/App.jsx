import { useEffect, useState } from 'react'
import { Brand, Welcome, Metrics, Reports, icons } from './Insights'
import { createElement } from 'react'
import { Operations, tools } from './Operations'
import { Invoice } from './Business'
import './live.css'
import { AccountHelp, LiveTools } from './Upgrade'
import './premium.css'

const pages = {
  Overview: [],
  Products: [
    'name',
    'sku',
    'category',
    'price',
    'unitCost',
    'quantity',
    'reorderLevel',
    'expiryDate',
  ],
  Inventory: ['productId', 'direction', 'quantity'],
  Sales: ['productId', 'quantity', 'customerId', 'note'],
  Orders: ['customerName', 'totalAmount', 'status'],
  Customers: ['name', 'email', 'phone', 'city', 'status'],
  Suppliers: [
    'name',
    'contact',
    'email',
    'phone',
    'category',
    'city',
    'status',
  ],
  Analytics: [],
}
const label = (key) =>
  key[0].toUpperCase() +
  key.slice(1).replace(/[A-Z]/g, (c) => ' ' + c.toLowerCase())
const money = (n) =>
  Number(n).toLocaleString('en-IN', { style: 'currency', currency: 'INR' })
const resource = (page) =>
  page === 'Inventory' ? 'products' : page.toLowerCase()

async function api(path, token, method = 'GET', body) {
  const headers = { 'Content-Type': 'application/json' }
  if (token) headers.Authorization = 'Bearer ' + token
  const res = await fetch('/api/' + path, {
    method,
    headers,
    body: JSON.stringify(body),
  })
  const data = await res.json().catch(() => null)
  if (!res.ok || (!data && res.status !== 204)) {
    if (token && res.status === 401) window.dispatchEvent(new Event('expired'))
    throw Error(
      data?.message ||
        (res.status === 403
          ? 'You do not have access to this action.'
          : null) ||
        (res.status === 401
          ? 'Check your email and password.'
          : 'Request failed. Check that the API is running.'),
    )
  }
  return data
}

export default function App() {
  const [session, setSession] = useState(() =>
    JSON.parse(sessionStorage.getItem('stoq')),
  )
  const [offline, setOffline] = useState(!navigator.onLine)
  useEffect(() => {
    const sync = () => setOffline(!navigator.onLine)
    window.addEventListener('offline', sync)
    window.addEventListener('online', sync)
    return () => {
      window.removeEventListener('offline', sync)
      window.removeEventListener('online', sync)
    }
  }, [])
  const [help, setHelp] = useState(false)
  const [signupCode, sentCode] = useState(false)
  const [register, setRegister] = useState(false)
  const [page, setPage] = useState('Overview')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  function logout(message = '') {
    sessionStorage.removeItem('stoq')
    setSession(null)
    setRegister(false)
    setPage('Overview')
    setError(message)
  }
  useEffect(() => {
    const expire = () => logout('Session expired. Please sign in again.')
    window.addEventListener('expired', expire)
    return () => window.removeEventListener('expired', expire)
  }, [])
  async function login(e) {
    e.preventDefault()
    setBusy(true)
    setError('')
    try {
      const fields = Object.fromEntries(new FormData(e.currentTarget))
      if (
        register &&
        !signupCode &&
        (await api('auth/email/policy', null)).verifyOnSignup
      ) {
        await api('auth/email/request', null, 'POST', {
          email: fields.email,
          purpose: 'SIGNUP',
        })
        sentCode(true)
        return
      }
      const data = await api(
        register ? 'auth/register' : 'auth/login',
        null,
        'POST',
        fields,
      )
      sessionStorage.setItem('stoq', JSON.stringify(data))
      if (register && !data.user.verified && !import.meta.env.VITE_CLOUD) setPage('Settings')
      sentCode(false)
      setSession(data)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }
  async function demo() {
    setBusy(true)
    try {
      const fields = {
        email: 'portfolio@example.test',
        password: 'Demo-on-loopback-only',
      }
      let data
      try {
        data = await api('auth/login', null, 'POST', fields)
      } catch {
        data = await api('auth/register', null, 'POST', {
          ...fields,
          name: 'Demo owner',
        })
      }
      sessionStorage.setItem('stoq', JSON.stringify(data))
      setSession(data)
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }
  if (!session && help)
    return (
      <main className="signin">
        <Welcome />
        <AccountHelp api={api} back={() => setHelp(false)} />
      </main>
    )
  if (!session)
    return (
      <main className="signin">
        <Welcome />
        <form key={register ? 'register' : 'login'} onSubmit={login}>
          <Brand />
          {offline && (
            <p>
              Offline · Sign-in and stock changes need the local inventory
              server.
            </p>
          )}
          <h1>{register ? 'Create account' : 'Welcome back'}</h1>
          {register && (
            <p>
              Start with an empty inventory. Only you can access your stock,
              sales and reports.
            </p>
          )}
          {register && (
            <label>
              Name
              <input required name="name" maxLength="80" />
            </label>
          )}
          <label>
            Email
            <input required name="email" type="email" readOnly={signupCode} />
          </label>
          <label>
            Password
            <input
              required
              name="password"
              autoComplete={register ? 'new-password' : 'current-password'}
              type="password"
              minLength={register ? 12 : 6}
              maxLength={register ? 64 : 100}
            />
          </label>
          {register && <small>Use a passphrase of 12–64 characters.</small>}
          {signupCode && (
            <>
              <label>
                Code from your inbox
                <input name="code" required autoComplete="one-time-code" />
              </label>
              <button
                type="button"
                className="help"
                onClick={() => sentCode(false)}
              >
                Edit email or request another code
              </button>
            </>
          )}
          <button disabled={busy}>
            {signupCode
              ? 'Verify and create account'
              : register
                ? 'Create account'
                : 'Sign in'}
          </button>
          {import.meta.env.VITE_CLOUD && <small>Public beta · Use sample inventory. Email recovery is unavailable. Save your password securely.</small>}
          {!register && !import.meta.env.VITE_CLOUD && (
            <button
              className="help"
              type="button"
              onClick={() => setHelp(true)}
            >
              Forgot password?
            </button>
          )}
          <button
            className="help"
            type="button"
            disabled={busy}
            onClick={() => {
              setError('')
              sentCode(false)
              setRegister(!register)
            }}
          >
            {register
              ? 'Already have an account? Sign in'
              : 'Create new account'}
          </button>
          {import.meta.env.VITE_DEMO === 'true' && (
            <button disabled={busy} type="button" onClick={demo}>
              Explore demo · simulated data
            </button>
          )}
          {error && <p role="alert">{error}</p>}
        </form>
      </main>
    )
  const menu = [
    'Overview',
    'Notifications',
    'Products',
    'Inventory',
    'Warehouses',
    'Import',
    'Scanner',
    'History',
    'Sales',
    'Orders',
    'Customers',
    'Suppliers',
    'Purchasing',
    'Expenses',
    'Performance',
    'Analytics',
    'Planning',
    'Accuracy',
    'Assistant',
    'Settings',
  ]
  return (
    <div className="live">
      <aside>
        <Brand />
        <LiveTools
          token={session.accessToken}
          api={api}
          open={() => setPage('Notifications')}
        />
        {import.meta.env.VITE_DEMO === 'true' && <span>Demo · simulated</span>}
        <select
          aria-label="Workspace page"
          className="mobile-pages"
          value={page}
          disabled={busy}
          onChange={(e) => setPage(e.target.value)}
        >
          {menu.map((p) => (
            <option key={p} value={p}>
              {p === 'Analytics' ? 'Reports' : p}
            </option>
          ))}
        </select>
        <nav>
          {menu.map((p) => (
            <div key={p}>
              {{
                Overview: 'Dashboard',
                Products: 'Inventory',
                Settings: 'Account',
                Sales: 'Commerce',
                Expenses: 'Finance',
                Planning: 'Intelligence',
              }[p] && (
                <small>
                  {
                    {
                      Overview: 'Dashboard',
                      Products: 'Inventory',
                      Settings: 'Account',
                      Sales: 'Commerce',
                      Expenses: 'Finance',
                      Planning: 'Intelligence',
                    }[p]
                  }
                </small>
              )}
              <button
                disabled={busy}
                aria-current={page === p}
                onClick={() => setPage(p)}
              >
                {createElement(icons[p] || tools[p])}
                {p === 'Analytics' ? 'Reports' : p}
              </button>
            </div>
          ))}
        </nav>
        <span>{session.user.name}</span>
        <button disabled={busy} onClick={() => logout()}>
          Sign out
        </button>
      </aside>
      {tools[page] ? (
        <Operations
          key={page}
          page={page}
          token={session.accessToken}
          api={api}
        />
      ) : (
        <Workspace
          owner={session.user.name}
          key={page}
          page={page}
          token={session.accessToken}
          busy={busy}
          setBusy={setBusy}
        />
      )}
    </div>
  )
}

function Workspace({ page, token, busy, setBusy, owner }) {
  useEffect(() => {
    if (page !== 'Overview') return
    const changed = () => refresh((r) => r + 1)
    window.addEventListener('inventory-change', changed)
    return () => window.removeEventListener('inventory-change', changed)
  }, [page])
  const [invoice, print] = useState(null)
  const [customer, filterCustomer] = useState('')
  const [data, setData] = useState(null)
  const [error, setError] = useState('')
  const [query, setQuery] = useState('')
  const [edit, setEdit] = useState(null)
  const [revision, refresh] = useState(0)
  const summary = !pages[page].length
  const inventory = page === 'Inventory'
  const sale = page === 'Sales'
  const orders = page === 'Orders'
  const path = resource(page)
  useEffect(() => {
    let active = true
    setData(null)
    setError('')
    Promise.all([
      api(summary ? 'products' : path, token),
      summary
        ? api('reports/summary', token)
        : sale
          ? api('products', token)
          : null,
      page === 'Analytics' ? api('reports/monthly', token) : null,
      sale ? api('customers', token) : [],
    ])
      .then(([rows, extra, monthly, customers]) => {
        if (active) setData({ rows, extra, monthly, customers })
      })
      .catch((err) => {
        if (active) setError(err.message)
      })
    return () => {
      active = false
    }
  }, [revision, path, summary, sale, token, page])
  async function save(url, method, body) {
    setBusy(true)
    setError('')
    try {
      const saved = await api(url, token, method, body)
      if (sale) print(saved)
      setEdit(null)
      refresh((n) => n + 1)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }
  function submit(event) {
    event.preventDefault()
    const fields = Object.fromEntries(new FormData(event.currentTarget))
    for (const key of [
      'productId',
      'quantity',
      'reorderLevel',
      'price',
      'totalAmount',
    ])
      if (key in fields) fields[key] = Number(fields[key])
    for (const k of ['customerId', 'expiryDate', 'unitCost'])
      if (fields[k] === '') fields[k] = null
    if (inventory)
      return save(
        'products/' + fields.productId + '/stock/' + fields.direction,
        'PATCH',
        { quantity: fields.quantity },
      )
    if (edit.id && orders)
      return save(path + '/' + edit.id + '/status', 'PATCH', fields)
    return edit.id
      ? save(path + '/' + edit.id, 'PUT', fields)
      : save(path, 'POST', fields)
  }
  const columns = summary
    ? ['name', 'sku', 'quantity', 'reorderLevel']
    : inventory
      ? ['name', 'sku', 'quantity', 'reorderLevel']
      : sale
        ? [
            'productName',
            'customerName',
            'quantity',
            'unitPrice',
            'totalAmount',
            'soldAt',
            'note',
          ]
        : orders
          ? ['orderNumber', ...pages.Orders]
          : pages[page]
  const rows = data?.rows.filter(
    (row) =>
      (!customer || String(row.customerId) === customer) &&
      columns.some((k) =>
        String(row[k] ?? '')
          .toLowerCase()
          .includes(query.toLowerCase()),
      ),
  )
  const low = (row) => row.quantity <= row.reorderLevel
  const action = inventory
    ? 'Adjust stock'
    : sale
      ? 'Record sale'
      : 'Add ' + page.slice(0, -1).toLowerCase()
  return (
    <main>
      <header>
        <div>
          <small>STOQ / WORKSPACE</small>
          <h1>{page === 'Analytics' ? 'Reports' : page}</h1>
        </div>
        {summary && (
          <button className="quiet" onClick={() => refresh((n) => n + 1)}>
            Refresh
          </button>
        )}
        {data && !summary && !edit && (
          <button onClick={() => setEdit({})}>{action}</button>
        )}
      </header>
      {error && (
        <p role="alert">
          {error}{' '}
          {!data && (
            <button onClick={() => refresh((n) => n + 1)}>Retry</button>
          )}
        </p>
      )}
      {!data && !error && <p>Loading…</p>}
      {data && (
        <>
          {invoice && (
            <Invoice owner={owner} sale={invoice} close={() => print(null)} />
          )}
          {sale && (
            <label>
              Customer purchase history
              <select
                value={customer}
                onChange={(e) => filterCustomer(e.target.value)}
              >
                <option value="">All customers</option>
                {data.customers.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name} · {c.id}
                  </option>
                ))}
              </select>
            </label>
          )}
          {page === 'Overview' && <Metrics data={data} money={money} />}
          {data.monthly && <Reports monthly={data.monthly} token={token} />}
          {edit && (
            <form onSubmit={submit}>
              {(orders && edit.id ? ['status'] : pages[page]).map((key) => {
                const options =
                  key === 'customerId'
                    ? [
                        ['', 'Walk-in customer'],
                        ...data.customers.map((c) => [
                          c.id,
                          c.name + ' · ' + c.id,
                        ]),
                      ]
                    : key === 'productId'
                      ? (sale ? data.extra : data.rows).map((p) => [
                          p.id,
                          p.name +
                            ' · ' +
                            p.sku +
                            ' (' +
                            p.quantity +
                            ' available)',
                        ])
                      : key === 'direction'
                        ? [
                            ['in', 'Stock in'],
                            ['out', 'Stock out'],
                          ]
                        : key === 'status'
                          ? (orders
                              ? [
                                  'Draft',
                                  'Processing',
                                  'Paid',
                                  'Shipped',
                                  'Completed',
                                  'Cancelled',
                                ]
                              : ['Active', 'Inactive']
                            ).map((s) => [s, s])
                          : null
                const decimal = ['price', 'totalAmount', 'unitCost'].includes(
                  key,
                )
                const numeric =
                  decimal || ['quantity', 'reorderLevel'].includes(key)
                return (
                  <label key={key}>
                    {key === 'productId'
                      ? 'Product'
                      : key === 'customerId'
                        ? 'Customer'
                        : key === 'unitCost'
                          ? 'Purchase cost (INR)'
                          : label(key)}
                    {options ? (
                      <select
                        required={key !== 'customerId'}
                        name={key}
                        defaultValue={edit[key] ?? ''}
                      >
                        {key === 'productId' && (
                          <option value="">Choose product</option>
                        )}
                        {options.map(([id, text]) => (
                          <option key={id} value={id}>
                            {text}
                          </option>
                        ))}
                      </select>
                    ) : (
                      <input
                        name={key}
                        defaultValue={
                          edit[key] ?? (key === 'reorderLevel' ? 5 : '')
                        }
                        placeholder={
                          key === 'sku' && !edit.id
                            ? 'Auto-generated if blank'
                            : undefined
                        }
                        required={
                          (numeric && key !== 'unitCost') ||
                          ['name', 'customerName'].includes(key) ||
                          (key === 'sku' && !!edit.id)
                        }
                        type={
                          key === 'expiryDate'
                            ? 'date'
                            : numeric
                              ? 'number'
                              : key === 'email'
                                ? 'email'
                                : 'text'
                        }
                        min={key === 'quantity' && (sale || inventory) ? 1 : 0}
                        step={decimal ? '0.01' : 1}
                      />
                    )}
                  </label>
                )
              })}
              <button disabled={busy}>Save</button>
              <button
                disabled={busy}
                type="button"
                className="quiet"
                onClick={() => {
                  setEdit(null)
                  setError('')
                }}
              >
                Cancel
              </button>
            </form>
          )}
          {summary && (
            <h2>
              {page === 'Overview' ? 'Needs restocking' : 'Stock by product'}
            </h2>
          )}
          <>
            <input
              type="search"
              aria-label="Search records"
              placeholder="Search records…"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
            />
            <div className="records">
              <table>
                <thead>
                  <tr>
                    {columns.map((k) => (
                      <th key={k}>{label(k)}</th>
                    ))}
                    {!summary && !inventory && <th>Actions</th>}
                  </tr>
                </thead>
                <tbody>
                  {(page === 'Overview' ? rows.filter(low) : rows).map(
                    (row) => (
                      <tr key={row.id}>
                        {columns.map((k) => (
                          <td
                            key={k}
                            className={
                              k === 'quantity' && low(row) ? 'low' : ''
                            }
                          >
                            {[
                              'price',
                              'unitCost',
                              'unitPrice',
                              'totalAmount',
                            ].includes(k) && row[k] != null
                              ? money(row[k])
                              : k === 'soldAt'
                                ? new Date(row[k]).toLocaleString()
                                : (row[k] ?? '—')}
                          </td>
                        ))}
                        {sale && (
                          <td>
                            <button
                              className="quiet"
                              onClick={() => print(row)}
                            >
                              Invoice
                            </button>
                            {!row.reversalOf &&
                              !data.rows.some(
                                (r) => r.reversalOf === row.id,
                              ) && (
                                <button
                                  disabled={busy}
                                  onClick={() =>
                                    confirm(
                                      'Refund this entire sale and restore stock?',
                                    ) &&
                                    save('sales/' + row.id + '/return', 'POST')
                                  }
                                >
                                  Return
                                </button>
                              )}
                          </td>
                        )}
                        {!summary && !inventory && !sale && (
                          <td>
                            <button
                              disabled={busy || !!edit}
                              className="quiet"
                              onClick={() => setEdit(row)}
                            >
                              {orders ? 'Status' : 'Edit'}
                            </button>
                            <button
                              disabled={busy || !!edit}
                              className="quiet"
                              onClick={() =>
                                confirm(
                                  'Delete ' +
                                    (row.name || row.orderNumber) +
                                    '?',
                                ) && save(path + '/' + row.id, 'DELETE')
                              }
                            >
                              Delete
                            </button>
                          </td>
                        )}
                      </tr>
                    ),
                  )}
                </tbody>
              </table>
              {!(page === 'Overview' ? rows.filter(low) : rows).length && (
                <p>
                  {page === 'Overview' && !query
                    ? 'All products are above their reorder level.'
                    : 'No matching records.'}
                </p>
              )}
            </div>
          </>
        </>
      )}
    </main>
  )
}
