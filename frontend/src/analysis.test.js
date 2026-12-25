import test from 'node:test'
import assert from 'node:assert/strict'
import { financials, intent, answer, alerts } from './analysis.js'

test('returns reverse costs and revenue without removing expenses', () => {
  const row = { unitCost: 3.25, quantity: 2, totalAmount: 10 }
  assert.equal(financials([row], [{ amount: 2.25 }]).profit, 1.25)
  assert.equal(
    financials(
      [row, { ...row, quantity: -2, totalAmount: -10 }],
      [{ amount: 2 }],
    ).profit,
    -2,
  )
  assert.equal(financials([{ ...row, unitCost: null }], []).profit, null)
})
test('local assistant routes questions and uses stock data', () => {
  assert.equal(
    intent('Which product generated the highest revenue last month?'),
    'best',
  )
  assert.equal(intent('Which products should I restock this month?'), 'restock')
  assert.equal(intent('What is my profit?'), 'profit')
  assert.equal(intent('What is the weather?'), null)
  const item = {
    sku: 'ABC-1',
    name: 'Mouse',
    unitCost: 20,
    quantity: 2,
    reorderLevel: 4,
  }
  const data = {
    products: [item],
    sales: [],
    expenses: [],
    monthly: { report: { month: '2026-03', lines: [{ ...item, order: 2 }] } },
  }
  assert.match(answer('What should I restock?', data), /buy 2 units · ₹40/)
  assert.equal(
    answer('How many ABC-1 units are left?', data),
    'Mouse · 2 units',
  )
})
test('low stock, expiry and unusual sales are reported separately', () => {
  const products = [
    {
      id: 1,
      name: 'Milk',
      expiryDate: '2000-01-01',
      quantity: 2,
      reorderLevel: 2,
    },
  ]
  const sales = [10, 1, 1, 1, 1].map((quantity) => ({ productId: 1, quantity }))
  assert.deepEqual(
    alerts(products, sales).map((a) => a[0]),
    ['Low stock', 'Expired', 'Large sale'],
  )
})

test('portfolio questions use the snapshot month and accept explicit reporting periods', () => {
  const data = {
    products: [{ id: 7, name: 'Lamp', sku: 'SKU-L' }],
    sales: [
      {
        productId: 7,
        soldAt: '2024-12-02',
        totalAmount: 123,
        quantity: 1,
        unitCost: 40,
      },
    ],
    expenses: [],
    monthly: { report: { month: '2025-01', lines: [] } },
  }
  assert.match(answer('Revenue last month', data), /2024-12.*123/)
  assert.match(answer('Revenue in 2024-12', data), /2024-12.*123/)
  assert.match(answer('Revenue this month', data), /2025-01.*0.00/)
})

test('unit sales, missing sales, product scope and expenses use separate calculations', () => {
  const data = {
    products: [
      { id: 1, sku: 'A', name: 'Desk Lamp' },
      { id: 2, sku: 'B', name: 'Chair' },
    ],
    sales: [
      {
        soldAt: '2026-04-10',
        productId: 1,
        quantity: 4,
        totalAmount: 100,
        unitCost: 15,
      },
      {
        soldAt: '2026-04-11',
        productId: 1,
        quantity: -1,
        totalAmount: -25,
        unitCost: 15,
      },
    ],
    expenses: [{ incurred: '2026-04-10', amount: 8 }],
    monthly: { report: { month: '2026-04', lines: [] } },
  }
  assert.match(
    answer('How many lamps did I sell?', data, 'units'),
    /3 net units/,
  )
  assert.match(answer('Show my expenses', data, 'expenses'), /8.00/)
  assert.match(answer('What did not sell?', data, 'slow'), /Chair/)
  assert.match(answer('Chair revenue', data, 'revenue'), /0.00/)
})
import { plan, grounded } from './conversation.js'
test('loss questions distinguish no data, expenses, break-even, missing costs and follow-ups', () => {
  const data = {
    products: [{ id: 1, sku: 'AAA', name: 'Lamp', quantity: 3, price: 20 }],
    sales: [],
    expenses: [],
    monthly: { report: { month: '2026-01', lines: [] } },
  }
  const ask = () => plan('is there any loss', data, null, 'unknown')
  assert.match(ask().direct, /can’t tell/)
  data.expenses.push({ incurred: '2026-01-10', amount: 5 })
  assert.match(ask().direct, /loss of ₹5/)
  data.sales.push({
    soldAt: '2026-01-10',
    productId: 1,
    quantity: 1,
    totalAmount: 20,
    unitCost: null,
  })
  assert.match(ask().direct, /no unit cost/)
  data.sales[0].unitCost = 15
  assert.match(ask().direct, /break-even/)
  data.sales[0].unitCost = 17
  assert.match(ask().direct, /loss of ₹2/)
  assert.match(
    plan('why?', data, ask().state, 'help').direct,
    /expenses exceeded/,
  )
  data.sales.push({ ...data.sales[0], soldAt: '2025-12-02', unitCost: 10 })
  assert.match(
    plan('what about last month?', data, ask().state, 'stock').direct,
    /profit of ₹10.*December 2025/,
  )
  assert.match(
    plan('How do I reduce that loss?', data, ask().state, 'profit').direct,
    /₹2.00 more gross profit/,
  )
  assert.match(
    plan('Did I make a loss in December 2025?', data, undefined, 'profit')
      .direct,
    /profit of ₹10/,
  )
  assert.equal(grounded('Try 10%', 'Net sales ₹10'), false)
  assert.equal(grounded('Net sales ₹59', 'Net sales ₹50'), false)
  assert.equal(grounded('Net sales ₹50', 'Net sales ₹50.00'), true)
})
import {
  allocate,
  scenario,
  decision,
  idleStock,
  supplierRating,
} from './planning.js'
import { localLanguage } from './languages.js'
test('bounded budget selects the best feasible whole units even when a greedy choice loses', () => {
  const rows = [
    { id: 1, cost: 6, price: 13, need: 1 },
    { id: 2, cost: 5, price: 10, need: 2 },
    { id: 3, cost: null, need: 10, price: 50 },
  ]
  const plan = allocate(rows, 10)
  assert.equal(plan.profit, 10)
  assert.equal(plan.spent, 10)
  assert.equal(plan.items[0].buy, 2)
  assert.equal(plan.excluded.length, 1)
  for (let budget = 0; budget < 30; budget++) {
    const candidate = allocate(rows, budget)
    const brute = Math.max(
      ...[0, 1].flatMap((a) =>
        [0, 1, 2].map((b) => (6 * a + 5 * b <= budget ? a * 7 + b * 5 : 0)),
      ),
    )
    assert.equal(candidate.profit, brute)
    assert.ok(candidate.spent <= budget)
  }
})
test('idle stock distinguishes missing costs and short histories', () => {
  const d = idleStock(
    [
      { stock: 5, cost: 12, idle: 60 },
      { stock: 8, cost: null, idle: 70 },
      { stock: 1, cost: 30, idle: 59 },
    ],
    60,
  )
  assert.equal(d.total, 60)
  assert.equal(d.missing, 1)
  assert.equal(d.items.length, 2)
})
test('supplier rating counts overdue orders but not future promises', () => {
  const scores = supplierRating(
    [
      { supplierId: 1, dueDate: '2025-01-02', delivered: '2025-01-01' },
      { supplierId: 1, dueDate: '2025-01-01' },
      { supplierId: 1, dueDate: '2025-01-08' },
    ],
    1,
    '2025-01-04',
  )
  assert.deepEqual(scores, { count: 2, score: 50 })
})
test('fixed expense scenario and multilingual results use the same sales', () => {
  const data = {
    products: [{ id: 1, name: 'Mouse', sku: 'AAA', quantity: 2 }],
    monthly: { report: { month: '2026-01' } },
    sales: [
      {
        productId: 1,
        soldAt: '2026-01-12',
        totalAmount: 100,
        unitCost: 70,
        quantity: 1,
      },
    ],
    expenses: [{ incurred: '2026-01-12', amount: 10 }],
    planning: { rows: [] },
  }
  assert.equal(scenario(data, '2026-01', 0, -20, 0).projected, 14)
  assert.match(decision('What if sales drop 20%?', data).direct, /14.00/)
  assert.match(localLanguage('मेरा लाभ कितना है', data).direct, /20.00/)
  assert.match(localLanguage('లాభం ఎంత', data).direct, /20.00/)
  data.sales[0].unitCost = null
  assert.equal(scenario(data, '2026-01').projected, null)
})
