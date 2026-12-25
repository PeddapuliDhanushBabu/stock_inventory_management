import {
  Area,
  AreaChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
export default function Trend({ values }: { values: [string, number][] }) {
  const data = [...values]
    .reverse()
    .map(([period, amount]) => ({ period, amount }))
  return (
    <div className="trend" aria-label="Net sales in Indian rupees">
      <ResponsiveContainer width="100%" height={240}>
        <AreaChart
          data={data}
          margin={{ top: 18, right: 18, left: 12, bottom: 8 }}
        >
          <defs>
            <linearGradient id="fillTrend" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor="#19b899" stopOpacity=".35" />
              <stop offset="100%" stopColor="#19b899" stopOpacity=".02" />
            </linearGradient>
          </defs>
          <CartesianGrid
            vertical={false}
            strokeDasharray="4 6"
            stroke="#869c9a55"
          />
          <XAxis dataKey="period" fontSize={11} minTickGap={32} />
          <YAxis
            fontSize={11}
            width={72}
            tickFormatter={(n) => '₹' + Number(n).toLocaleString('en-IN')}
          />
          <Tooltip
            contentStyle={{
              background: '#143a3c',
              color: 'white',
              border: 'none',
              borderRadius: 12,
            }}
            itemStyle={{ color: '#81f4ce' }}
            formatter={(n) => '₹' + Number(n).toLocaleString('en-IN')}
          />
          <Area
            dataKey="amount"
            name="Net sales"
            type="linear"
            stroke="#14a189"
            strokeWidth={3}
            dot={{ r: 3 }}
            fill="url(#fillTrend)"
            isAnimationActive={false}
          />
        </AreaChart>
      </ResponsiveContainer>
    </div>
  )
}
