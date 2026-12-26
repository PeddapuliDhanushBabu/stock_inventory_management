import { Voice } from './Voice'
import { localLanguage } from './languages'
import { Planning } from './Planning.jsx'
import { decision } from './planning'
import { FiCompass } from 'react-icons/fi'
import { Performance, Purchasing } from './Business'
import { useState, useEffect, useRef } from 'react'
import { money, localDay, sum, financials, alerts } from './analysis'
import { plan, grounded } from './conversation'
import {
  FiMapPin,
  FiUpload,
  FiClock,
  FiCamera,
  FiMessageCircle,
  FiBell,
  FiSettings,
  FiActivity,
  FiDollarSign,
  FiTruck,
  FiTarget,
} from 'react-icons/fi'

import { PersonalSettings } from './PersonalSettings'
import { Warehouses, BulkImport, Leaderboard } from './Upgrade'
const sources = {
  Planning: ['planning', 'sales', 'expenses', 'reports/monthly'],
  Warehouses: ['warehouses', 'products'],
  Import: [],
  Scanner: ['products'],
  History: ['history'],
  Assistant: ['products', 'sales', 'expenses', 'reports/monthly'],
  Notifications: ['products', 'sales', 'reports/monthly'],
  Settings: ['automation'],
  Purchasing: ['quotes', 'products', 'suppliers'],
  Performance: ['products', 'sales', 'expenses', 'history', 'reports/monthly'],
  Accuracy: ['reports/accuracy', 'products'],
  Expenses: ['expenses'],
}
export const tools = {
  Planning: FiCompass,
  Warehouses: FiMapPin,
  Import: FiUpload,
  Scanner: FiCamera,
  History: FiClock,
  Assistant: FiMessageCircle,
  Notifications: FiBell,
  Settings: FiSettings,
  Purchasing: FiTruck,
  Performance: FiActivity,
  Accuracy: FiTarget,
  Expenses: FiDollarSign,
}

import { Table } from './Table'
export function Operations({ page, api, token }) {
  const [data, set] = useState(null),
    [error, fail] = useState(''),
    [version, refresh] = useState(0),
    [busy, lock] = useState(false)
  useEffect(() => {
    let active = true
    const paths = sources[page]
    Promise.all(
      paths.map(async (path) => [
        path.split('/').pop(),
        await api(path, token),
      ]),
    )
      .then((entries) => {
        if (active) set(Object.fromEntries(entries))
      })
      .catch((err) => {
        if (active) fail(err.message)
      })
    return () => {
      active = false
    }
  }, [page, version, token, api])
  useEffect(() => {
    if (!['Notifications', 'Planning', 'Performance'].includes(page)) return
    const changed = () => refresh((r) => r + 1)
    window.addEventListener('inventory-change', changed)
    return () => window.removeEventListener('inventory-change', changed)
  }, [page])
  async function save(path, body, method = 'POST') {
    if (busy) return
    lock(true)
    fail('')
    try {
      await api(path, token, method, body)
      refresh((v) => v + 1)
      return true
    } catch (e) {
      fail(e.message)
      return false
    } finally {
      lock(false)
    }
  }
  return (
    <main>
      <header>
        <div>
          <small>STOQ / WORKSPACE</small>
          <h1>{page}</h1>
        </div>
        <button
          className="quiet"
          onClick={() => {
            fail('')
            refresh((v) => v + 1)
          }}
        >
          Refresh
        </button>
      </header>
      {error && <p role="alert">{error}</p>}
      {data ? (
        <Panel
          token={token}
          api={api}
          page={page}
          data={data}
          save={save}
          busy={busy}
        />
      ) : (
        !error && 'Loading…'
      )}
    </main>
  )
}
export function Panel({ page, data, save, busy, token, api }) {
  const { history, expenses, automation, products, sales, monthly, accuracy } =
    data
  const [q, search] = useState('')
  switch (page) {
    case 'Planning':
      return <Planning data={data} />
    case 'Import':
      return <BulkImport token={token} />
    case 'Warehouses':
      return (
        <Warehouses
          store={data.warehouses}
          products={products}
          save={save}
          busy={busy}
        />
      )
    case 'Scanner':
      return <Scanner products={products} />
    case 'Assistant':
      return <Chat data={data} api={api} token={token} />
    case 'Performance':
      return <Performance data={data} />
    case 'Purchasing':
      return <Purchasing data={data} save={save} busy={busy} />
    case 'Settings':
      return <PersonalSettings api={api} token={token} initial={automation} />
    case 'Expenses':
      return (
        <>
          <form
            onSubmit={async (e) => {
              e.preventDefault()
              const f = e.currentTarget
              if (await save('expenses', Object.fromEntries(new FormData(f))))
                f.reset()
            }}
          >
            <label>
              Description
              <input required name="description" />
            </label>
            <label>
              Amount (INR)
              <input
                required
                type="number"
                step=".01"
                min=".01"
                name="amount"
              />
            </label>
            <label>
              Date
              <input
                required
                type="date"
                name="incurred"
                defaultValue={localDay()}
                max={localDay()}
              />
            </label>
            <button disabled={busy}>Add expense</button>
          </form>
          <Table
            head={['Date', 'Description', 'Amount']}
            rows={expenses.map((e) => [
              e.incurred,
              e.description,
              money(e.amount),
            ])}
          />
        </>
      )
    case 'Notifications':
      return (
        <>
          {monthly && (
            <article>
              {monthly.email} · Last report sent for {monthly.lastSent}
            </article>
          )}
          <Table
            head={['Alert', 'Product', 'Details']}
            rows={alerts(products, sales)}
          />
        </>
      )
    case 'History': {
      const prior = new Map()
      const rows = [...history]
        .reverse()
        .map((r) => {
          const before = prior.get(r.productId)
          const after = r.removed ? 0 : r.quantity
          prior.set(r.productId, after)
          return [
            new Date(r.time).toLocaleString(),
            r.sku,
            r.name,
            r.removed ? 'Removed' : before == null ? 'Opening' : after - before,
            after,
            money(r.price),
          ]
        })
        .reverse()
      return (
        <>
          <input
            type="search"
            placeholder="Filter by name or SKU"
            value={q}
            onChange={(e) => search(e.target.value)}
          />
          <Table
            head={['Recorded', 'SKU', 'Product', 'Change', 'Balance', 'Price']}
            rows={rows.filter((r) =>
              (r[1] + ' ' + r[2]).toLowerCase().includes(q.toLowerCase()),
            )}
          />
        </>
      )
    }
    case 'Accuracy': {
      const mae = (k) =>
        (
          sum(accuracy, (r) => Math.abs(r[k] - r.actual)) / accuracy.length
        ).toFixed(2)
      return (
        <>
          <article>
            <h3>Forecast accuracy</h3>
            <Leaderboard rows={accuracy} />
            {accuracy.length
              ? 'All ' +
                accuracy.length +
                ' available comparisons · Trend ' +
                mae('predicted') +
                ' units · Previous month baseline ' +
                mae('baseline') +
                ' units'
              : 'Four completed months from the first sale are needed to evaluate a prediction.'}
            <p>
              Each test uses only earlier months. Lower error is better. Actual
              units are net of returns.
            </p>
          </article>
          <Table
            head={[
              'Month',
              'Item',
              'Predicted',
              'Actual',
              'Absolute error',
              'Baseline',
              'Smoothing',
              'Forest',
              '3-month average',
            ]}
            rows={accuracy.map((r) => [
              r.month,
              products.find((p) => p.id === r.productId)?.name,
              r.predicted,
              r.actual,
              Math.abs(r.predicted - r.actual),
              r.baseline,
              r.smoothed,
              r.forest,
              r.moving,
            ])}
          />
        </>
      )
    }
  }
}
function Chat({ data, api, token }) {
  const field = useRef(null)
  const [thread, update] = useState([])
  const [waiting, wait] = useState(false)
  async function ask(q) {
    if (!q.trim() || waiting) return
    wait(true)
    try {
      q = q.trim()
      const previous = thread.find((entry) => entry[2])?.[2]
      const extra = ['customers', 'orders', 'suppliers', 'warehouses'].filter(
        (key) => new RegExp(key.slice(0, -1), 'i').test(q),
      )
      const [result, live] = await Promise.all([
        api('assistant', token, 'POST', { text: q }),
        token
          ? Promise.all(
              [...sources.Assistant, ...extra].map(async (path) => [
                path.split('/').pop(),
                await api(path, token),
              ]),
            ).then(Object.fromEntries)
          : data,
      ])
      const route = ['coverage', 'idle', 'budget', 'simulation'].includes(
        result.intent,
      )
        ? result.intent
        : null
      if (
        token &&
        (route ||
          previous?.tool ||
          /run out|tied up|blocked|dead stock|idle stock|what if|budget|stock.?out|₹|days left|unsold|slow.moving/i.test(
            q,
          ))
      ) {
        live.planning = await api('planning', token)
      }
      const { state, direct, context, complex, tool } =
        localLanguage(q, live, previous) ||
        decision(q, live, previous, route) ||
        plan(q, live, previous, result.intent)
      let message = direct,
        engine = tool || 'Calculated from your records'
      if (token && context && !import.meta.env.VITE_CLOUD) {
        const history = thread
          .slice(0, 4)
          .reverse()
          .map(
            ([question, reply]) =>
              'User: ' + question + '\nStoq: ' + reply.slice(0, 350),
          )
          .join('\n')
          .slice(-1700)
        const generated = await api('assistant/chat', token, 'POST', {
          question: q,
          history,
          facts: context,
        }).catch(() => null)
        if (grounded(generated?.reply, context)) {
          message = generated.reply
          engine = 'Qwen · local AI · check important figures'
        } else if (complex || !result.intent || result.intent === 'unknown') {
          message =
            'I couldn’t verify an answer to that question. Try naming a product, a month or a specific measure such as net sales.'
          engine = generated?.reply
            ? 'Unverified figures withheld'
            : 'Local chat unavailable'
        }
      }
      update((t) => [
        [q, message, state, token ? engine : 'Simulated inventory'],
        ...t.slice(0, 19),
      ])
    } catch (err) {
      update((t) => [[q, err.message], ...t])
    } finally {
      wait(false)
    }
  }
  return (
    <>
      <article>
        <h3>Inventory assistant</h3>
        {import.meta.env.VITE_CLOUD && <p>Calculated answers only. Try the questions below. Free-form AI runs in the desktop version.</p>}
        {thread.length > 0 && (
          <button
            type="button"
            className="quiet"
            disabled={waiting}
            onClick={() => update([])}
          >
            New chat
          </button>
        )}
        {waiting && (
          <p role="status">Checking your records and preparing a reply…</p>
        )}
        <p>
          Ask in English or try stock, sales, expenses and profit in Hindi or
          Telugu. Follow up with “What about last month?”{' '}
          {token
            ? 'Each answer checks your latest stock and sales.'
            : 'Answers use simulated sales.'}
        </p>
        {[
          'What can I buy with ₹20,000?',
          'Show dead stock for 60 days',
          'When will I run out?',
          'What if sales drop 20%?',
          'What should I restock?',
          'Highest revenue last month',
          'Low stock',
          'Forecast demand',
          'Am I making a loss?',
          'Expiring soon',
          'How many units did I sell?',
          'Show my expenses',
        ].map((q) => (
          <button className="quiet" key={q} onClick={() => ask(q)}>
            {q}
          </button>
        ))}
      </article>
      <Voice field={field} />
      <form
        className="ask"
        onSubmit={(e) => {
          e.preventDefault()
          ask(e.target.elements.question.value)
          e.target.reset()
        }}
      >
        <input
          required
          ref={field}
          name="question"
          maxLength={500}
          aria-label="Question"
          placeholder="Ask about your inventory or follow up…"
        />
        <button disabled={waiting}>Ask</button>
      </form>
      {thread.map(([q, a, , engine], i) => (
        <article className="response" key={i}>
          <h3>{q}</h3>
          <div>{a}</div>
          {engine && <small>{engine}</small>}
        </article>
      ))}
    </>
  )
}
function Scanner({ products }) {
  const [code, setCode] = useState(''),
    [running, start] = useState(false),
    [error, fail] = useState('')
  const video = useRef(null)
  useEffect(() => {
    if (!running) return
    let stopped = false,
      controls
    import('@zxing/browser')
      .then(async ({ BrowserMultiFormatReader }) => {
        if (stopped) return
        controls = await new BrowserMultiFormatReader().decodeFromVideoDevice(
          undefined,
          video.current,
          (result, err, control) => {
            if (result && !stopped) {
              setCode(result.getText())
              control.stop()
              start(false)
            }
          },
        )
        if (stopped) controls.stop()
      })
      .catch(() => {
        if (!stopped) {
          fail('Camera unavailable. Allow camera access or choose a photo.')
          start(false)
        }
      })
    return () => {
      stopped = true
      controls?.stop()
    }
  }, [running])
  async function photo(file) {
    if (!file) return
    start(false)
    fail('')
    setCode('')
    const url = URL.createObjectURL(file)
    try {
      const { BrowserMultiFormatReader } = await import('@zxing/browser')
      const result = await new BrowserMultiFormatReader().decodeFromImageUrl(
        url,
      )
      setCode(result.getText())
    } catch {
      fail('No readable barcode or QR code found.')
    } finally {
      URL.revokeObjectURL(url)
    }
  }
  const matches = products.filter(
    (p) => p.sku.toLowerCase() === code.trim().toLowerCase(),
  )
  return (
    <>
      <article>
        <h3>Find a product by SKU</h3>
        <p>
          Scan a barcode or QR code containing the exact SKU, or use a USB
          scanner.
        </p>
        <button
          onClick={() => {
            fail('')
            start(!running)
          }}
        >
          {running ? 'Stop camera' : 'Use camera'}
        </button>
        {running && <video ref={video} muted playsInline />}
        <label>
          Scan an image
          <input
            type="file"
            accept="image/*"
            onChange={(e) => photo(e.target.files[0])}
          />
        </label>
        <label>
          Scan or type SKU
          <input
            autoFocus
            value={code}
            onChange={(e) => setCode(e.target.value)}
          />
        </label>
        {error && <p role="alert">{error}</p>}
      </article>
      {code && (
        <Table
          head={['SKU', 'Product', 'Available', 'Price']}
          rows={matches.map((p) => [p.sku, p.name, p.quantity, money(p.price)])}
        />
      )}
    </>
  )
}
