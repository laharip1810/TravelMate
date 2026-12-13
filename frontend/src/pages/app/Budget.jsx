import { useEffect, useState } from 'react';
import { useOutletContext } from 'react-router-dom';
import { Bar, BarChart, CartesianGrid, Cell, Legend, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis, Area, AreaChart } from 'recharts';
import { AlertTriangle, Save, Wallet } from 'lucide-react';
import { expenseApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useToast } from '../../context/ToastContext';
import { Alert, AnimatedNumber, Button, EmptyState, ErrorState, Loading, Progress, StatCard } from '../../components/ui/primitives';
import { Input } from '../../components/ui/Form';
import { CATEGORY_COLORS, EXPENSE_CATEGORIES } from '../../utils/constants';
import { date, money, percent, titleCase } from '../../utils/format';

export default function Budget() {
  const { trip, canEdit, reloadTrip } = useOutletContext();
  const toast = useToast();
  const { data: b, loading, error, reload, setData } = useAsync(() => expenseApi.budget(trip.id), [trip.id]);
  const [alloc, setAlloc] = useState({});
  const [total, setTotal] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!b) return;
    setAlloc(Object.fromEntries(b.categories.map((c) => [c.category, Number(c.allocated) || ''])));
    setTotal(b.totalBudget);
  }, [b]);

  if (loading && !b) return <Loading />;
  if (error) return <ErrorState error={error} onRetry={reload} />;
  const fmt = (v) => money(v, b.currency);

  const save = async () => {
    setSaving(true);
    try {
      const res = await expenseApi.allocations(trip.id, {
        totalBudget: total === '' ? null : String(total),
        allocations: EXPENSE_CATEGORIES.map((c) => ({ category: c, amount: String(alloc[c] || 0) })),
      });
      setData(res);
      reloadTrip();
      toast.success('Budget saved');
    } catch (e) { toast.error(e); } finally { setSaving(false); }
  };

  const pie = b.categories.filter((c) => Number(c.spent) > 0).map((c) => ({ name: titleCase(c.category), value: Number(c.spent), key: c.category }));
  const bars = b.categories.filter((c) => Number(c.spent) > 0 || Number(c.allocated) > 0)
    .map((c) => ({ name: titleCase(c.category), Allocated: Number(c.allocated), Spent: Number(c.spent) }));
  const daily = b.dailySpend.map((d) => ({ date: date(d.date, { day: 'numeric', month: 'short' }), amount: Number(d.amount) }));
  const allocSum = Object.values(alloc).reduce((s, v) => s + (Number(v) || 0), 0);

  return (
    <div className="stack">
      <div className="grid-4 stagger">
        <StatCard icon={Wallet} label="Total budget" value={<AnimatedNumber value={b.totalBudget} format={fmt} />} />
        <StatCard icon={Wallet} tone="rose" label="Spent" value={<AnimatedNumber value={b.totalSpent} format={fmt} />} hint={`${b.expenseCount} expenses`} />
        <StatCard icon={Wallet} tone="gold" label="Remaining" value={<AnimatedNumber value={b.remaining} format={fmt} />} />
        <StatCard icon={AlertTriangle} tone="navy" label="Utilisation" value={percent(b.utilizationPercent)} />
      </div>
      <div className="card"><Progress value={b.utilizationPercent} /><p className="xs muted mt-2" style={{ marginBottom: 0 }}>{b.rateNote}</p></div>
      {b.warnings.length > 0 && <Alert tone="warning" title="Budget warnings"><ul className="list-reset">{b.warnings.map((w) => <li key={w}>• {w}</li>)}</ul></Alert>}

      <div className="grid-2">
        <div className="card">
          <h3>Spending by category</h3>
          {pie.length ? (
            <div style={{ height: 300 }}>
              <ResponsiveContainer>
                <PieChart>
                  <Pie data={pie} dataKey="value" nameKey="name" innerRadius={70} outerRadius={110} paddingAngle={3} animationDuration={900}>
                    {pie.map((p) => <Cell key={p.key} fill={CATEGORY_COLORS[p.key]} />)}
                  </Pie>
                  <Tooltip formatter={(v) => fmt(v)} />
                  <Legend />
                </PieChart>
              </ResponsiveContainer>
            </div>
          ) : <EmptyState icon={Wallet} title="No expenses yet" />}
        </div>
        <div className="card">
          <h3>Allocated vs spent</h3>
          {bars.length ? (
            <div style={{ height: 300 }}>
              <ResponsiveContainer>
                <BarChart data={bars} margin={{ left: 0, right: 8 }}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#eee" />
                  <XAxis dataKey="name" tick={{ fontSize: 11 }} />
                  <YAxis tick={{ fontSize: 11 }} />
                  <Tooltip formatter={(v) => fmt(v)} />
                  <Legend />
                  <Bar dataKey="Allocated" fill="#1e3a8a" radius={[6, 6, 0, 0]} animationDuration={900} />
                  <Bar dataKey="Spent" fill="#14b8a6" radius={[6, 6, 0, 0]} animationDuration={900} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          ) : <EmptyState title="Set category budgets below" />}
        </div>
      </div>

      {daily.length > 1 && (
        <div className="card">
          <h3>Daily spending</h3>
          <div style={{ height: 240 }}>
            <ResponsiveContainer>
              <AreaChart data={daily}>
                <defs><linearGradient id="g1" x1="0" y1="0" x2="0" y2="1"><stop offset="5%" stopColor="#14b8a6" stopOpacity={0.4} /><stop offset="95%" stopColor="#14b8a6" stopOpacity={0} /></linearGradient></defs>
                <CartesianGrid strokeDasharray="3 3" stroke="#eee" />
                <XAxis dataKey="date" tick={{ fontSize: 11 }} />
                <YAxis tick={{ fontSize: 11 }} />
                <Tooltip formatter={(v) => fmt(v)} />
                <Area type="monotone" dataKey="amount" stroke="#0d9488" fill="url(#g1)" strokeWidth={2} animationDuration={900} />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        </div>
      )}

      <div className="card">
        <div className="card-header"><h3>Category budgets</h3>{canEdit && <Button variant="primary" icon={Save} loading={saving} onClick={save}>Save budget</Button>}</div>
        <div className="form-grid mb-4"><Input label={`Total trip budget (${b.currency})`} type="number" min="0" step="0.01" value={total} disabled={!canEdit} onChange={(e) => setTotal(e.target.value)} /></div>
        <div className="table-wrap">
          <table className="table">
            <thead><tr><th>Category</th><th>Allocated ({b.currency})</th><th>Spent</th><th>Remaining</th><th style={{ width: 200 }}>Used</th></tr></thead>
            <tbody>
              {b.categories.map((c) => (
                <tr key={c.category}>
                  <td><span className="row"><i style={{ width: 10, height: 10, borderRadius: 4, background: CATEGORY_COLORS[c.category], display: 'inline-block' }} /> {titleCase(c.category)}</span></td>
                  <td><input className="input" style={{ height: 36, maxWidth: 160 }} type="number" min="0" step="0.01" disabled={!canEdit} value={alloc[c.category] ?? ''} onChange={(e) => setAlloc({ ...alloc, [c.category]: e.target.value })} aria-label={`${c.category} allocation`} /></td>
                  <td className="nowrap">{fmt(c.spent)}</td>
                  <td className="nowrap" style={{ color: Number(c.remaining) < 0 ? 'var(--danger)' : undefined }}>{fmt(c.remaining)}</td>
                  <td>{Number(c.allocated) > 0 ? <><Progress value={c.utilizationPercent} /><span className="xs muted">{percent(c.utilizationPercent)}</span></> : <span className="xs muted">No allocation</span>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <p className={`xs mt-2 ${allocSum > Number(total) ? '' : 'muted'}`} style={{ color: allocSum > Number(total) ? 'var(--danger)' : undefined }}>
          Allocated {fmt(allocSum)} of {fmt(total || 0)}{allocSum > Number(total) ? ' — allocations exceed the total budget' : ''}
        </p>
      </div>
    </div>
  );
}
