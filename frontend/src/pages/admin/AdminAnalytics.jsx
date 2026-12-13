import { Area, AreaChart, Bar, BarChart, CartesianGrid, Cell, Legend, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { adminApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { ErrorState, Loading } from '../../components/ui/primitives';
import { CHART_COLORS } from '../../utils/constants';
import { titleCase } from '../../utils/format';

function ChartCard({ title, children, height = 280 }) {
  return <div className="card"><h3>{title}</h3><div style={{ height }}><ResponsiveContainer>{children}</ResponsiveContainer></div></div>;
}

function Counts({ title, rows, empty }) {
  return (
    <div className="card">
      <h3>{title}</h3>
      {rows.map((b) => <div key={b.name} className="between small" style={{ padding: '4px 0' }}><span>{titleCase(b.name)}</span><strong>{b.count}</strong></div>)}
      {!rows.length && <p className="muted small">{empty}</p>}
    </div>
  );
}

export default function AdminAnalytics() {
  const { data: a, loading, error, reload } = useAsync(() => adminApi.analytics(), []);
  if (loading && !a) return <Loading />;
  if (error) return <ErrorState error={error} onRetry={reload} />;
  const merged = a.tripsPerMonth.map((t, i) => ({ month: t.month, Trips: t.count, Signups: a.signupsPerMonth[i]?.count || 0 }));
  const cats = a.activityCategories.map((c) => ({ name: titleCase(c.name), value: c.count }));
  return (
    <div className="stack">
      <div className="grid grid-2">
        <ChartCard title="Trips and sign-ups per month">
          <AreaChart data={merged}>
            <CartesianGrid strokeDasharray="3 3" stroke="#ece3d3" /><XAxis dataKey="month" tick={{ fontSize: 11 }} /><YAxis allowDecimals={false} /><Tooltip /><Legend />
            <Area type="monotone" dataKey="Trips" stroke="#4e8b8a" fill="#4e8b8a" fillOpacity={0.18} strokeWidth={2} />
            <Area type="monotone" dataKey="Signups" stroke="#0e1a2b" fill="#0e1a2b" fillOpacity={0.08} strokeWidth={2} />
          </AreaChart>
        </ChartCard>
        <ChartCard title="Trips by status">
          <BarChart data={a.tripsByStatus.map((t) => ({ name: titleCase(t.name), value: t.count }))}><CartesianGrid strokeDasharray="3 3" stroke="#ece3d3" /><XAxis dataKey="name" tick={{ fontSize: 11 }} /><YAxis allowDecimals={false} /><Tooltip />
            <Bar dataKey="value" radius={[6, 6, 0, 0]}>{a.tripsByStatus.map((_, i) => <Cell key={i} fill={CHART_COLORS[i]} />)}</Bar></BarChart>
        </ChartCard>
        <ChartCard title="Activities by category">
          <PieChart><Pie data={cats} dataKey="value" nameKey="name" outerRadius={100} innerRadius={55}>{cats.map((_, i) => <Cell key={i} fill={CHART_COLORS[i % CHART_COLORS.length]} />)}</Pie><Tooltip /><Legend /></PieChart>
        </ChartCard>
        <ChartCard title="Most planned destinations">
          <BarChart layout="vertical" data={a.popularDestinations.map((p) => ({ name: p.name, Trips: p.count }))}><CartesianGrid strokeDasharray="3 3" stroke="#ece3d3" /><XAxis type="number" allowDecimals={false} /><YAxis type="category" dataKey="name" width={130} tick={{ fontSize: 11 }} /><Tooltip /><Bar dataKey="Trips" fill="#c29b4a" radius={[0, 6, 6, 0]} /></BarChart>
        </ChartCard>
      </div>
      <div className="grid grid-2">
        <Counts title="Booking records by type" rows={a.bookingTypes} empty="No booking records yet." />
        <Counts title="Expenses by category" rows={a.expenseCategories} empty="No expenses yet." />
      </div>
    </div>
  );
}
