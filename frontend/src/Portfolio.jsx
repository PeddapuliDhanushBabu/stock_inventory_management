import React, { useState } from 'react'
import { createRoot } from 'react-dom/client'
import data from '../../stock-inventory-backend/target/synthetic-portfolio.json'
import { Brand, Metrics, icons } from './Insights'
import { tools, Panel } from './Operations'
import { Table } from './Table'
import { money } from './analysis'
import './live.css'
import './premium.css'

const offline = async () => ({ engine: 'Local examples' })
function Portfolio() {
  const [page, set] = useState('Overview')
  const [dark, toggle] = useState(false)
  const pages = [
    'Overview',
    'Planning',
    'Performance',
    'Accuracy',
    'Assistant',
    'History',
    'Notifications',
  ]
  const low = data.products.filter((p) => p.quantity <= p.reorderLevel)
  return (
    <div data-theme={dark ? 'dark' : 'light'}>
      <div className="live">
        <aside>
          <Brand />
          <div className="utilities">
            <button onClick={() => toggle(!dark)}>
              {dark ? 'Light' : 'Dark'} mode
            </button>
          </div>
          <select
            className="mobile-pages"
            aria-label="Portfolio page"
            value={page}
            onChange={(e) => set(e.target.value)}
          >
            {pages.map((p) => (
              <option key={p}>{p}</option>
            ))}
          </select>
          <nav>
            {pages.map((name) => (
              <button
                key={name}
                aria-current={name === page}
                onClick={() => {
                  set(name)
                  window.scrollTo(0, 0)
                }}
              >
                {React.createElement(icons[name] || tools[name])}
                {name}
              </button>
            ))}
          </nav>
          <span>Read-only portfolio</span>
        </aside>
        <main>
          <header>
            <div>
              <small>SIMULATED DATA / {data.monthly.report.month}</small>
              <h1>{page}</h1>
            </div>
            <a
              download="sample-stock.xlsx"
              href={
                'data:application/vnd.openxmlformats-officedocument.spreadsheetml.sheet;base64,' +
                data.workbook
              }
            >
              Sample Excel report
            </a>
          </header>
          {page === 'Overview' ? (
            <>
              <Metrics
                data={{ rows: data.products, extra: data.summary }}
                money={money}
              />
              <h2>Replenishment priorities</h2>
              <Table
                head={[
                  'Product',
                  'Units left',
                  'Reorder level',
                  'Suggested purchase',
                ]}
                rows={low.map((p) => [
                  p.name,
                  p.quantity,
                  p.reorderLevel,
                  data.monthly.report.lines.find((l) => l.sku === p.sku)?.order,
                ])}
              />
              <p>
                Explore Performance for trends, Accuracy for model results and
                Assistant for questions about these simulated transactions.
              </p>
            </>
          ) : (
            <Panel key={page} page={page} data={data} api={offline} />
          )}
        </main>
      </div>
    </div>
  )
}
createRoot(document.getElementById('root')).render(<Portfolio />)
