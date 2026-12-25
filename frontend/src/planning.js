import { financials, money, sum } from './analysis.js'
const cents = (n) => Math.round(n * 100)
export function allocate(rows, budget) {
  const limit = Math.max(0, Math.floor(Number(budget) * 100 + 1e-6)) || 0
  const candidates = rows
    .filter((r) => r.need > 0 && r.cost > 0 && r.price > r.cost)
    .map((r) => ({
      ...r,
      c: cents(r.cost),
      gain: cents(r.price) - cents(r.cost),
    }))
    .sort(
      (a, b) =>
        b.gain / b.c - a.gain / a.c ||
        (a.days ?? Infinity) - (b.days ?? Infinity),
    )
  const excluded = rows.filter(
    (r) => r.need > 0 && !(r.cost > 0 && r.price > r.cost),
  )
  let states = [{ spend: 0, profit: 0 }],
    work = 0,
    exact = true
  outer: for (const row of candidates) {
    let left = Math.min(row.need, Math.floor(limit / row.c))
    for (let batch = 1; left > 0; batch *= 2) {
      const n = Math.min(left, batch)
      left -= n
      work += states.length
      if (work > 120000) {
        exact = false
        break outer
      }
      const more = states
        .filter((s) => s.spend + row.c * n <= limit)
        .map((s) => ({
          spend: s.spend + n * row.c,
          profit: s.profit + n * row.gain,
          prev: s,
          row,
          n,
        }))
      let best = -1
      states = states
        .concat(more)
        .sort((a, b) => a.spend - b.spend || b.profit - a.profit)
        .filter((s) => {
          if (s.profit <= best) return false
          best = s.profit
          return true
        })
    }
  }
  let chosen = states.at(-1)
  if (!exact) {
    chosen = { spend: 0, profit: 0 }
    for (const row of candidates) {
      const n = Math.min(row.need, Math.floor((limit - chosen.spend) / row.c))
      if (n)
        chosen = {
          spend: chosen.spend + n * row.c,
          profit: chosen.profit + n * row.gain,
          prev: chosen,
          row,
          n,
        }
    }
  }
  const counts = new Map()
  for (let s = chosen; s.row; s = s.prev)
    counts.set(s.row.id, (counts.get(s.row.id) || 0) + s.n)
  return {
    exact,
    excluded,
    spent: chosen.spend / 100,
    remaining: (limit - chosen.spend) / 100,
    profit: chosen.profit / 100,
    items: candidates
      .filter((r) => counts.has(r.id))
      .map((r) => ({ ...r, buy: counts.get(r.id) })),
  }
}
export function idleStock(rows, days) {
  const items = rows
    .filter((r) => r.stock > 0 && r.idle >= days)
    .sort((a, b) => b.idle - a.idle)
  return {
    items,
    missing: items.filter((r) => r.cost == null).length,
    total: sum(items, (r) => cents(r.cost || 0) * r.stock) / 100,
  }
}
export function scenario(data, period, price = 0, volume = 0, cost = 0) {
  const sales = data.sales.filter((s) => s.soldAt.startsWith(period)),
    expenses = data.expenses.filter((e) => e.incurred.startsWith(period))
  const t = financials(sales, expenses),
    scale = 1 + volume / 100
  const revenue = cents(t.revenue * (1 + price / 100) * scale),
    goods = cents(t.cost * (1 + cost / 100) * scale)
  return {
    ...t,
    available: !!(sales.length || expenses.length),
    projected:
      t.missing || (!sales.length && !expenses.length)
        ? null
        : (revenue - goods - cents(t.spend)) / 100,
  }
}
export function supplierRating(quotes, id, today) {
  const due = quotes.filter(
    (q) => q.supplierId === id && (q.delivered || q.dueDate < today),
  )
  const good = due.filter((q) => q.delivered && q.delivered <= q.dueDate).length
  return {
    count: due.length,
    score: due.length ? Math.round((100 * good) / due.length) : null,
  }
}
export function decision(q, data, previous, route) {
  const rows = data.planning?.rows
  if (!rows) return null
  const base = data.monthly.report.month
  const prior = new Date(base + '-01T00:00:00Z')
  prior.setUTCMonth(prior.getUTCMonth() - 1)
  const period =
    q.match(/\b\d{4}-(0[1-9]|1[0-2])\b/)?.[0] ||
    (/last month|previous month/i.test(q)
      ? prior.toISOString().slice(0, 7)
      : base)
  const state = { period, ids: [], kind: 'planning' }
  const query = q.toLowerCase().replace(/(\d),(?=\d)/g, '$1')
  const reply = (direct, tool) => ({ direct, state: { ...state, tool }, tool })
  const budget = query.match(
    /(?:₹|rs\.?|inr|budget(?: of)?|under|spend|with)\s*(\d+(?:\.\d{1,2})?)\s*(k\b)?/,
  )
  if (
    (budget &&
      /buy|budget|order|purchase|spend|restock|replenish/.test(query)) ||
    (previous?.tool === 'Purchase budget' && budget)
  ) {
    const amount = Number(budget[1]) * (budget[2] ? 1000 : 1)
    if (!Number.isFinite(amount) || amount > 1e9)
      return reply('Use a budget up to ₹1,00,00,00,000.', 'Purchase budget')
    const plan = allocate(rows, amount)
    return reply(
      (plan.items
        .map((r) => r.name + ' × ' + r.buy + ' · ' + money(r.buy * r.cost))
        .join('\n') || 'No qualifying purchase fits this budget.') +
        '\nSpend ' +
        money(plan.spent) +
        ' · Unused ' +
        money(plan.remaining) +
        ' · Potential gross profit ' +
        money(plan.profit) +
        ' if all units sell at list prices. ' +
        (plan.exact ? 'Maximized gross profit' : 'Ranked by return per rupee') +
        ' within reorder needs. ' +
        plan.excluded.length +
        ' needs excluded for missing or nonpositive cost or margin.',
      'Purchase budget',
    )
  }
  if (route === 'budget' && !budget)
    return reply(
      'What is your purchase budget in rupees? Try “With ₹20,000”.',
      'Purchase budget',
    )
  if (
    route === 'idle' ||
    /dead stock|slow.moving|tied up|idle stock|blocked|not sold in|unsold|बिका नहीं|అమ్ముడుకాని/.test(
      query,
    ) ||
    (previous?.tool === 'Idle stock' && /\d+ days/.test(query))
  ) {
    const days = Number(query.match(/(\d+)\s*days/)?.[1] || 30),
      d = idleStock(rows, days)
    return reply(
      d.items.length +
        ' products with no recorded sale for at least ' +
        days +
        ' days. Known cost tied up ' +
        money(d.total) +
        '. ' +
        d.missing +
        ' missing costs.\n' +
        d.items
          .map((r) => r.name + ' · ' + r.idle + ' days · ' + r.stock + ' units')
          .join('\n'),
      'Idle stock',
    )
  }
  if (
    route === 'coverage' ||
    /run out|stock.?out|last me|days of stock|days left|stock cover|ఎన్ని రోజులు|कितने दिन/.test(
      query,
    )
  ) {
    if (!rows.length)
      return reply(
        'Add a product and record sales to estimate coverage.',
        'Stock coverage',
      )
    const matches = rows.filter(
      (r) =>
        query.includes(r.name.toLowerCase()) ||
        query.split(/\s/).includes(r.sku.toLowerCase()),
    )
    return reply(
      (matches.length ? matches : rows)
        .map(
          (r) =>
            r.name +
            ' · ' +
            (r.stock === 0
              ? 'out of stock'
              : r.stockOut
                ? r.stockOut + ' (~' + r.days + ' days)'
                : 'no reliable date') +
            ' · ' +
            r.units +
            ' net units over ' +
            r.observed +
            ' days',
        )
        .join('\n') + '\nAssumes steady demand and no new deliveries.',
      'Stock coverage',
    )
  }
  if (
    (route === 'simulation' || /what if|simulate|scenario/.test(query)) &&
    query.includes('%')
  ) {
    const factors = [0, 0, 0]
    for (const part of query.split(/\band\b|,/)) {
      const amount = part.match(/([+-]?\d+(?:\.\d+)?)\s*%/)
      const index = /cost/.test(part)
        ? 2
        : /price/.test(part)
          ? 0
          : /demand|volume|sales|units/.test(part)
            ? 1
            : -1
      if (amount && index >= 0)
        factors[index] = /decreas|down|lower|drop|fall|cut|reduc/.test(part)
          ? -Math.abs(Number(amount[1]))
          : Number(amount[1])
    }
    if (!factors.some(Boolean) || factors.some((v) => v < -100 || v > 1000))
      return reply(
        'Specify a percentage change to price, volume or cost between −100% and +1000%.',
        'Simulation',
      )
    const s = scenario(data, period, ...factors)
    return reply(
      s.projected == null
        ? 'Enter sales with unit costs or expenses for ' + period + ' first.'
        : period +
            ' · Estimated profit changes from ' +
            money(s.profit) +
            ' to ' +
            money(s.projected) +
            '. Price ' +
            factors[0] +
            '%, volume ' +
            factors[1] +
            '%, cost ' +
            factors[2] +
            '%. Expenses stay fixed. This scenario assumes constant product mix.',
      'Simulation',
    )
  }
  if (route === 'simulation')
    return reply(
      'Give me a percentage and a measure, for example “What if costs rise 10%?”',
      'Simulation',
    )
  return null
}
