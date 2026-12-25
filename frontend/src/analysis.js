export const money = (n) =>
  Number(n).toLocaleString('en-IN', { style: 'currency', currency: 'INR' })
export const sum = (list, fn) => list.reduce((acc, row) => acc + fn(row), 0)
export function financials(sales, expenses) {
  const revenue = sum(sales, (s) => Math.round(s.totalAmount * 100))
  const cost = sum(sales, (s) => Math.round(s.unitCost * 100) * s.quantity)
  const spend = sum(expenses, (e) => Math.round(e.amount * 100))
  const missing = sales.filter((s) => s.unitCost == null).length
  return {
    revenue: revenue / 100,
    cost: cost / 100,
    spend: spend / 100,
    missing,
    profit: missing ? null : (revenue - cost - spend) / 100,
  }
}
export function localDay(date = new Date()) {
  return [
    date.getFullYear(),
    String(date.getMonth() + 1).padStart(2, '0'),
    String(date.getDate()).padStart(2, '0'),
  ].join('-')
}
export function alerts(products, sales = []) {
  const result = []
  for (const p of products) {
    if (p.quantity <= p.reorderLevel)
      result.push([
        !p.quantity ? 'Out of stock' : 'Low stock',
        p.name,
        p.quantity + ' available · reorder level ' + p.reorderLevel,
      ])
    const days = p.expiryDate
      ? (Date.parse(p.expiryDate) - Date.parse(localDay())) / 86400000
      : Infinity
    if (days <= 30 && p.quantity > 0)
      result.push([days < 0 ? 'Expired' : 'Expires soon', p.name, p.expiryDate])
    const recent = sales
      .filter((s) => s.productId === p.id && s.quantity > 0)
      .slice(0, 11)
    if (
      recent.length >= 5 &&
      recent[0].quantity >
        (3 * sum(recent.slice(1), (s) => s.quantity)) / (recent.length - 1)
    )
      result.push([
        'Large sale',
        p.name,
        recent[0].quantity + ' units · over 3× the previous average',
      ])
  }
  return result
}

const examples = {
  expenses: ['operating expenses spent'],
  units: ['how many units sold', 'how many products did I sell'],
  slow: ['no sales', 'slow moving items'],
  help: ['hello', 'help', 'hi'],
  restock: [
    'restock replenish reorder purchase buy shortage',
    'what should i order',
    'restock',
    'buy',
    'reorder',
    'purchase cost restocking',
  ],
  low: ['low stock running out shortage', 'below threshold', 'out of stock'],
  expiry: ['expired products expiry dates', 'expiring soon'],
  best: [
    'best selling highest revenue top seller',
    'top product by sales',
    'most popular',
  ],
  profit: ['profit loss margin net income'],
  revenue: ['total revenue sales turnover', 'how much did we sell'],
  value: ['inventory value worth valuation'],
  forecast: ['predict demand forecast expected sales'],
  stock: ['how many available units', 'quantity stock left'],
}
const words = (text) =>
  new Set(
    text
      .toLowerCase()
      .match(/[a-z0-9]+/g)
      ?.filter(
        (w) =>
          ![
            'a',
            'the',
            'i',
            'are',
            'in',
            'of',
            'and',
            'my',
            'should',
            'which',
            'is',
            'to',
            'what',
            'how',
            'this',
            'last',
            'month',
            'products',
          ].includes(w),
      ),
  )
// Nearest labelled example using binary bag-of-words cosine similarity.
export function intent(text) {
  const query = words(text)
  let best = 0,
    match = null
  for (const [key, samples] of Object.entries(examples))
    for (const sample of samples) {
      const terms = words(sample)
      const score =
        [...terms].filter((t) => query.has(t)).length /
        Math.sqrt(terms.size * query.size)
      if (score > best) {
        best = score
        match = key
      }
    }
  return match
}
export function profitSummary(period, records, expenses, scope = '') {
  const label =
    new Date(period + '-01T12:00:00').toLocaleString('en-IN', {
      month: 'long',
      year: 'numeric',
    }) + scope
  if (!records.length && !expenses.length)
    return (
      'I can’t tell yet. There are no recorded sales, returns or expenses for ' +
      label +
      '. Enter sales with unit costs and any expenses, or ask about another month.'
    )
  const t = financials(records, expenses)
  const basis = scope ? ' before shared store expenses' : ''
  if (t.missing)
    return (
      'I can’t determine profit or loss for ' +
      label +
      '. ' +
      t.missing +
      ' sale or return records have no unit cost. Net sales were ' +
      money(t.revenue) +
      ' and recorded expenses were ' +
      money(t.spend) +
      '.'
    )
  const verdict =
    t.profit < 0
      ? 'The records show a loss of ' + money(-t.profit)
      : t.profit > 0
        ? 'The records show a profit of ' + money(t.profit)
        : 'The records show break-even, with no profit or loss'
  return (
    verdict +
    basis +
    ' for ' +
    label +
    '.\nNet sales ' +
    money(t.revenue) +
    ' − cost of goods sold ' +
    money(t.cost) +
    (scope ? '' : ' − expenses ' + money(t.spend)) +
    ' = ' +
    money(t.profit) +
    '.' +
    (!records.length ? ' Only expenses were recorded.' : '')
  )
}
export function answer(
  text,
  { products, sales, expenses, monthly },
  classification,
) {
  const q = text.toLowerCase()
  const tokens = new Set(q.match(/[a-z0-9_-]+/g) || [])
  const exact = products.filter(
    (p) =>
      (' ' + q.replace(/[^a-z0-9_-]+/g, ' ') + ' ').includes(
        ' ' + p.name.toLowerCase().replace(/[^a-z0-9_-]+/g, ' ') + ' ',
      ) ||
      (p.sku.length > 1 && tokens.has(p.sku.toLowerCase())),
  )
  const named = exact.length
    ? exact
    : products.filter((p) =>
        p.name
          .toLowerCase()
          .split(/\W+/)
          .some((w) => w.length >= 4 && (tokens.has(w) || tokens.has(w + 's'))),
      )
  const items = named.length ? named : products
  const lines = monthly.report.lines.filter((l) =>
    items.some((p) => p.sku === l.sku),
  )
  const today = new Date(monthly.report.month + '-01T12:00:00')
  const period =
    q.match(/\b\d{4}-(?:0[1-9]|1[0-2])\b/)?.[0] ??
    (/last month|previous month/.test(q)
      ? localDay(new Date(today.getFullYear(), today.getMonth() - 1, 1)).slice(
          0,
          7,
        )
      : monthly.report.month)
  const records = sales.filter(
    (s) =>
      s.soldAt.startsWith(period) && items.some((p) => p.id === s.productId),
  )
  const totals = financials(
    records,
    expenses.filter((e) => e.incurred.startsWith(period)),
  )
  const list = (rows) => rows.join('\n') || 'No matching items.'
  const kind = /\b(units? (are )?left|on hand|still available)\b/.test(q)
    ? 'stock'
    : classification || intent(q)
  if (
    ['units', 'profit', 'revenue', 'best', 'expenses', 'slow'].includes(kind) &&
    period > monthly.report.month
  )
    return 'That month is in the future. Ask for a demand forecast instead.'
  const scope = named.length ? ' · ' + items.map((p) => p.name).join(', ') : ''
  switch (kind) {
    case 'help':
      return 'Hi! I can check stock, recommend purchases, or compare sales and expenses. Try “How many units did I sell last month?”'
    case 'units':
      return (
        period +
        scope +
        ' · ' +
        sum(records, (s) => s.quantity) +
        ' net units sold'
      )
    case 'expenses':
      return period + ' · Total store expenses ' + money(totals.spend)
    case 'slow':
      return (
        period +
        ' · Products with no positive net sales\n' +
        list(
          items
            .filter(
              (p) =>
                sum(
                  records.filter((s) => s.productId === p.id),
                  (s) => s.quantity,
                ) <= 0,
            )
            .map((p) => p.name),
        )
      )
    case 'restock': {
      const orders = lines
        .filter((l) => l.order > 0)
        .map((l) => ({
          ...l,
          cost: items.find((p) => p.sku === l.sku)?.unitCost,
        }))
      if (!orders.length) return 'No restocking suggested.'
      const missing = orders.filter((l) => l.cost == null).length
      const total = missing
        ? 'Total unavailable · ' + missing + ' missing unit costs'
        : 'Estimated total · ' + money(sum(orders, (l) => l.order * l.cost))
      return list([
        ...orders.map(
          (l) =>
            l.name +
            ' · buy ' +
            l.order +
            ' units · ' +
            (l.cost == null ? 'cost unavailable' : money(l.order * l.cost)),
        ),
        total,
      ])
    }
    case 'expiry':
      return list(
        alerts(items)
          .filter((a) => a[0].startsWith('Expir'))
          .map((a) => a.join(' · ')),
      )
    case 'low':
      return list(
        items
          .filter((p) => p.quantity <= p.reorderLevel)
          .map((p) => p.name + ' · ' + p.quantity + ' left'),
      )
    case 'stock':
      return list(items.map((p) => p.name + ' · ' + p.quantity + ' units'))
    case 'forecast':
      return (
        monthly.report.target +
        ' forecast\n' +
        list(
          lines.map(
            (l) => l.name + ' · ' + (l.forecast ?? 'Collecting history'),
          ),
        )
      )
    case 'value':
      return (
        'Current inventory at listed prices · ' +
        money(sum(items, (p) => p.quantity * p.price))
      )
    case 'profit':
      return profitSummary(
        period,
        records,
        named.length
          ? []
          : expenses.filter((e) => e.incurred.startsWith(period)),
        scope,
      )
    case 'revenue':
      return period + scope + ' · Net sales ' + money(totals.revenue)
    case 'best': {
      const result = items
        .map((p) => [
          p.name,
          sum(
            records.filter((s) => p.id === s.productId),
            (s) => s.totalAmount,
          ),
        ])
        .sort((a, b) => b[1] - a[1])[0]
      return result?.[1] > 0
        ? period +
            ' · Highest net revenue · ' +
            result[0] +
            ' · ' +
            money(result[1])
        : 'No positive sales in ' + period
    }
    default:
      return 'Try asking about stock, reorder quantities, expiry, sales, profit or demand.'
  }
}
