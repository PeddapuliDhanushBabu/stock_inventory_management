import { financials, sum, money } from './analysis.js'

export function localLanguage(q, data, previous) {
  const hindi = /[\u0900-\u097f]/.test(q)
  if (!hindi && !/[\u0c00-\u0c7f]/.test(q)) return
  const t = (hi, te) => (hindi ? hi : te)
  const m = data.monthly.report.month
  const d = new Date(m + '-01T00:00:00Z')
  d.setUTCMonth(d.getUTCMonth() - 1)
  const period =
    q.match(/\d{4}-\d{2}/)?.[0] ||
    (/पिछल|గత నెల|పోయిన నెల/.test(q) ? d.toISOString().slice(0, 7) : m)
  const products = data.products.filter(
    (p) =>
      q.toLowerCase().includes(p.name.toLowerCase()) ||
      q.toLowerCase().split(/\s+/).includes(p.sku.toLowerCase()),
  )
  const rows = products.length ? products : data.products
  const sales = data.sales.filter(
    (s) =>
      s.soldAt.startsWith(period) &&
      (!products.length || products.some((p) => p.id === s.productId)),
  )
  const expenses = products.length
    ? []
    : data.expenses.filter((e) => e.incurred.startsWith(period))
  const f = financials(sales, expenses)
  const kind = /लाभ|नुकसान|मुनाफ|घाटा|लागत|లాభ|నష్ట/.test(q)
    ? 'profit'
    : /खर्च|ఖర్చ/.test(q)
      ? 'expenses'
      : /बिक्री|राजस्व|ఆదాయం|అమ్మక/.test(q)
        ? 'revenue'
        : /कम|తక్కువ/.test(q)
          ? 'low'
          : /स्टॉक|माल|स्टाक|స్టాక్|నిల్వ/.test(q)
            ? 'stock'
            : /पिछल|గత నెల/.test(q)
              ? previous?.kind
              : null
  const reply = (direct) => ({
    direct,
    tool: t('स्थानीय गणना', 'స్థానిక లెక్కలు'),
    state: { kind, period, ids: products.map((p) => p.id) },
  })
  if (kind === 'stock' || kind === 'low') {
    const items = rows.filter(
      (p) => kind === 'stock' || p.quantity <= p.reorderLevel,
    )
    return reply(
      t('कुल इकाइयाँ', 'మొత్తం యూనిట్లు') +
        ' · ' +
        sum(items, (p) => p.quantity) +
        '\n' +
        items.map((p) => p.name + ' · ' + p.quantity).join('\n'),
    )
  }
  if (!kind)
    return reply(
      t(
        'स्टॉक, कम स्टॉक, बिक्री, खर्च या लाभ के बारे में पूछें।',
        'స్టాక్, తక్కువ నిల్వ, అమ్మకాలు, ఖర్చులు లేదా లాభం గురించి అడగండి.',
      ),
    )
  if (kind === 'expenses' && products.length)
    return reply(t('खर्च पूरी दुकान के लिए हैं।', 'ఖర్చులు మొత్తం దుకాణానికి సంబంధించినవి.'))
  if (!sales.length && !expenses.length)
    return reply(
      period + ' · ' + t('इस महीने कोई रिकॉर्ड नहीं है।', 'ఈ నెలకు రికార్డులు లేవు.'),
    )
  const basis = period + ' · ' + t('बिक्री', 'అమ్మకాలు') + ' ' + money(f.revenue)
  if (kind === 'revenue') return reply(basis)
  if (kind === 'expenses')
    return reply(period + ' · ' + t('खर्च', 'ఖర్చులు') + ' ' + money(f.spend))
  if (f.missing)
    return reply(
      t(
        'खरीद लागत अधूरी है। लाभ नहीं बता सकता।',
        'కొనుగోలు ఖర్చు వివరాలు పూర్తిగా లేవు. లాభం చెప్పలేను.',
      ),
    )
  return reply(
    basis +
      '\n' +
      (f.profit < 0
        ? t('नुकसान', 'నష్టం')
        : f.profit > 0
          ? t('लाभ', 'లాభం')
          : t('न लाभ न हानि', 'లాభం లేదా నష్టం లేదు')) +
      ' ' +
      money(Math.abs(f.profit)) +
      (products.length ? t(' (दुकान के खर्च से पहले)', ' (ఇతర ఖర్చులకు ముందు)') : ''),
  )
}
