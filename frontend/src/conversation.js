import {
  answer,
  intent,
  money,
  sum,
  profitSummary,
  financials,
} from './analysis.js'

const periodPattern =
  /\b(?:last month|previous month|this month|\d{4}-(?:0[1-9]|1[0-2]))\b/i
const profitWords =
  /\b(loss(?:es)?|lose|lost money|profit(?:able|s)?|break[ -]?even|net income|in the red)\b/i
const advice =
  /\b(why|explain|advice|recommend|suggest|improve|reduce|avoid|strategy|tips|plan|increase|should i|what if|how can|how do|how to|what does|meaning|better)\b/i
const norm = (s) =>
  ' ' +
  s
    .toLowerCase()
    .replace(/[^\p{L}\p{N}_-]+/gu, ' ')
    .trim() +
  ' '
function monthBefore(month) {
  const [y, m] = month.split('-').map(Number)
  return m === 1 ? y - 1 + '-12' : y + '-' + String(m - 1).padStart(2, '0')
}
export function plan(question, data, previous, match) {
  const current = data.monthly.report.month
  const calendar = question.match(
    /\b(january|february|march|april|may|june|july|august|september|october|november|december)(?:\s+(\d{4}))?\b/i,
  )
  if (
    calendar &&
    (calendar[1].toLowerCase() !== 'may' ||
      calendar[2] ||
      /\bin may\b/i.test(question))
  ) {
    const number = String(
      new Date(calendar[1] + ' 1, 2000').getMonth() + 1,
    ).padStart(2, '0')
    const year =
      calendar[2] ||
      Number(current.slice(0, 4)) - (number > current.slice(5) ? 1 : 0)
    question = question.replace(calendar[0], year + '-' + number)
  }
  const when = question.match(periodPattern)?.[0]?.toLowerCase()
  const follow =
    previous &&
    (/^(and\b|what about|how about|why\b|explain|how can|how do|what should i do|what if|compare|give me more|last month|this month|previous month|break it down|tell me more)/i.test(
      question,
    ) ||
      /\b(it|its|them|that|those|these|same)\b/i.test(question))
  const named = data.products.filter(
    (p) =>
      norm(question).includes(norm(p.name)) ||
      (p.sku.length > 1 && norm(question).includes(norm(p.sku))),
  )
  const ids = named.length
    ? named.map((p) => p.id)
    : follow && !/whole|store|all products/i.test(question)
      ? previous.ids
      : []
  const items = ids.length
    ? data.products.filter((p) => ids.includes(p.id))
    : data.products
  const period = when?.endsWith('month')
    ? when === 'this month'
      ? current
      : monthBefore(current)
    : when || (follow ? previous.period : current)
  const justPeriod =
    when &&
    /^(and |what about |how about |in |for )?[? .]*$/i.test(
      question.replace(periodPattern, ''),
    )
  const kind =
    justPeriod && previous
      ? previous.kind
      : profitWords.test(question)
        ? 'profit'
        : /^(why|explain|break it down|tell me more)\b/i.test(question) &&
            previous
          ? previous.kind
          : match || intent(question)
  const state = { kind, period, ids }
  const records = data.sales.filter(
    (s) =>
      s.soldAt.startsWith(period) && (!ids.length || ids.includes(s.productId)),
  )
  const expenses = ids.length
    ? []
    : data.expenses.filter((e) => e.incurred.startsWith(period))
  const scope = ids.length ? ' · ' + items.map((p) => p.name).join(', ') : ''
  const scoped = { ...data, products: items }
  const direct =
    kind === 'profit' && period <= current
      ? profitSummary(period, records, expenses, scope)
      : answer(question.replace(periodPattern, '') + ' ' + period, scoped, kind)
  if (ids.length && !items.length)
    return {
      state,
      direct: 'That product is no longer in the current inventory.',
    }
  if (
    /\b(which|list|show|what)\b.*\b(products?|items?|skus?)\b/i.test(
      question,
    ) &&
    profitWords.test(question)
  ) {
    const margins = items
      .map((p) => {
        const entries = records.filter((s) => s.productId === p.id)
        return {
          name: p.name,
          count: entries.length,
          ...financials(entries, []),
        }
      })
      .filter((p) => p.count)
    if (!margins.length)
      return {
        state,
        direct: 'There are no recorded sales or returns for ' + period + '.',
      }
    const loss = /loss|losing|lost/i.test(question)
    const results = margins
      .filter((p) => !p.missing && (!loss || p.profit < 0))
      .sort((a, b) => (loss ? a.profit - b.profit : b.profit - a.profit))
    return {
      state,
      direct:
        'Gross results for ' +
        period +
        ' before shared store expenses.\n' +
        (results.map((p) => p.name + ' · ' + money(p.profit)).join('\n') ||
          'No matching products with complete costs.') +
        (margins.some((p) => p.missing)
          ? '\nSome products are excluded because unit costs are missing.'
          : ''),
    }
  }
  if (
    (kind === 'profit' || previous?.kind === 'profit') &&
    /\b(reduce|cut|avoid|recover|fix|improve|break even|what should i do)\b/i.test(
      question,
    ) &&
    !/\b(stock|inventory|reorder|warehouse)\b/i.test(question)
  ) {
    const totals = financials(records, expenses)
    const summary = profitSummary(period, records, expenses, scope)
    if ((!records.length && !expenses.length) || totals.missing)
      return { state, direct: summary }
    if (totals.profit < 0) {
      const largest = [...expenses].sort((a, b) => b.amount - a.amount)[0]
      const gap = money(-totals.profit)
      const review = largest
        ? 'Start by reviewing your largest expense, ' +
          largest.description +
          ' (' +
          money(largest.amount) +
          ').'
        : 'Check whether any items sold below their recorded unit cost.'
      return {
        state: { ...state, kind: 'profit' },
        direct:
          'You need ' +
          gap +
          ' more gross profit or ' +
          gap +
          ' less in costs to break even for ' +
          period +
          scope +
          ', assuming everything else stays the same. ' +
          review +
          '\n' +
          summary,
      }
    }
  }
  const complex =
    advice.test(question) ||
    /\b(compare|versus|vs|trend|top \d+|by category|since|today|yesterday|week|year|between|customer|supplier|warehouse|order status|margin|discount|price|cost price|cheapest|expensive|average)\b/i.test(
      question,
    )
  if (
    !complex &&
    !/\b(which|where|who|what caused|how come|reason|tips|suggestions)\b/i.test(
      question,
    ) &&
    ((kind === 'profit' && profitWords.test(question)) ||
      justPeriod ||
      /^(low stock|what should i restock\??|highest revenue last month|forecast demand|expiring soon|how many units did i sell\??|show my expenses)$/i.test(
        question,
      ))
  )
    return { state, direct }
  if (
    /^(why|explain|break it down)\b/i.test(question) &&
    kind === 'profit' &&
    previous &&
    !/how|reduce|avoid/i.test(question)
  ) {
    const t = financials(records, expenses)
    const reason =
      !records.length && !expenses.length
        ? 'No transactions were recorded, so a zero total would be misleading.'
        : t.missing
          ? 'Selling prices alone don’t show how much the items cost you.'
          : t.profit < 0
            ? t.cost > t.revenue
              ? 'The cost of the items sold exceeded net sales.'
              : 'Recorded expenses exceeded the gross profit from sales.'
            : 'I subtract the cost of sold items and recorded expenses from net sales.'
    return { state, direct: reason + '\n' + direct }
  }
  if (
    /\b(compare|vs|versus)\b/i.test(question) &&
    /last month|previous month/i.test(question) &&
    !/year|week/i.test(question)
  ) {
    const metric = profitWords.test(question)
      ? 'profit'
      : /\b(sales|revenue)\b/i.test(question)
        ? 'revenue'
        : previous?.kind
    if (['profit', 'revenue', 'expenses', 'units'].includes(metric)) {
      return {
        state: { ...state, kind: metric },
        direct: [current, monthBefore(current)]
          .map((m) => answer(m, scoped, metric))
          .join('\n\n'),
      }
    }
  }
  if (
    !complex &&
    /^(how many|number of|count)\b/i.test(question) &&
    /\b(products|skus|items|units)\b/i.test(question) &&
    !/\b(sold|sell|low|expired|expiring|category|cost|sold out|out of stock|above|below|more|less|over|under)\b/i.test(
      question,
    )
  ) {
    return {
      state,
      direct:
        'You have ' +
        items.length +
        ' distinct products and ' +
        sum(items, (p) => p.quantity) +
        ' units on hand' +
        scope +
        '.',
    }
  }
  if (
    !complex &&
    ids.length &&
    /\b(on hand|in stock|left|available)\b/i.test(question)
  )
    return { state, direct: answer('', scoped, 'stock') }
  if (
    /\b(stock|available|left)\b/i.test(question) &&
    !ids.length &&
    /\b[a-z]+-\d+\b/i.test(question.replace(periodPattern, ''))
  )
    return {
      state,
      direct:
        'I couldn’t find that SKU. Check the code or give me the product name.',
    }
  const rows = items.map((p) => {
    const sold = records.filter((s) => s.productId === p.id)
    const t = financials(sold, [])
    return {
      name: p.name,
      sku: p.sku,
      category: p.category,
      onHand: p.quantity,
      price: p.price,
      cost: p.unitCost ?? 'unknown',
      reorder: p.reorderLevel,
      expiry: p.expiryDate,
      unitsSold: sum(sold, (s) => s.quantity),
      netSales: t.revenue,
      grossProfit: t.profit,
    }
  })
  const facts = [
    'Current month ' +
      current +
      '. Selected month ' +
      period +
      '. ' +
      (ids.length ? 'Selected products only.' : 'Whole store.'),
    items.length +
      ' products, ' +
      sum(items, (p) => p.quantity) +
      ' units on hand, retail value ' +
      money(sum(items, (p) => p.quantity * p.price)) +
      '.',
    records.length +
      ' sales/return records. ' +
      sum(records, (s) => s.quantity) +
      ' net units sold.',
    profitSummary(period, records, expenses, scope),
    'Previous month ' +
      answer('revenue ' + monthBefore(period), scoped, 'revenue') +
      '. ' +
      answer('profit ' + monthBefore(period), scoped, 'profit'),
    'Low stock count ' +
      items.filter((p) => p.quantity <= p.reorderLevel).length,
    'Expense details ' + JSON.stringify(expenses.slice(0, 6)).slice(0, 450),
    'Related calculation (use only if relevant) ' +
      (kind && kind !== 'unknown' ? direct.slice(0, 700) : 'none'),
  ]
  for (const key of ['customers', 'orders', 'suppliers', 'warehouses']) {
    if (data[key]) {
      const list = data[key].sites ?? data[key]
      facts.push(
        key +
          ' count ' +
          list.length +
          '; sample ' +
          JSON.stringify(
            list
              .slice(0, 8)
              .map(
                ({
                  name,
                  label,
                  status,
                  category,
                  customerName,
                  totalAmount,
                }) => ({
                  name,
                  label,
                  status,
                  category,
                  customerName,
                  totalAmount,
                }),
              ),
          ).slice(0, 650),
      )
    }
  }
  const ranked = rows.sort((a, b) => b.netSales - a.netSales)
  facts.push(
    'Product details sorted by net sales, partial if fewer than product count:',
  )
  let context = facts.join('\n')
  for (const row of ranked) {
    const line = JSON.stringify(row)
    if (context.length + line.length > 6100) break
    context += '\n' + line
  }
  return { state, direct, context: context.slice(0, 6400), complex }
}

export function grounded(reply, context) {
  if (!reply?.trim()) return false
  if (reply.includes('%') && !context.includes('%')) return false
  const numbers = (s) =>
    (s.replace(/(\d),(?=\d)/g, '$1').match(/\d+(?:\.\d+)?/g) || []).map(Number)
  const known = new Set(numbers(context))
  return numbers(reply).every((n) => known.has(n))
}
