import { useState } from 'react';
import { useOutletContext } from 'react-router-dom';
import { ArrowRight, CheckCircle2, HandCoins, Trash2 } from 'lucide-react';
import { expenseApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useToast } from '../../context/ToastContext';
import { useAuth } from '../../context/AuthContext';
import { Avatar, Button, EmptyState, ErrorState, Loading } from '../../components/ui/primitives';
import { Modal } from '../../components/ui/Modal';
import { Input, Select } from '../../components/ui/Form';
import { dateTime, money } from '../../utils/format';

export default function ExpenseSplitting() {
  const { trip, canEdit, isOwner } = useOutletContext();
  const toast = useToast();
  const { user } = useAuth();
  const balances = useAsync(() => expenseApi.balances(trip.id), [trip.id]);
  const history = useAsync(() => expenseApi.settlements(trip.id), [trip.id]);
  const [settle, setSettle] = useState(null);
  const [saving, setSaving] = useState(false);

  const refresh = () => { balances.reload(); history.reload(); };
  const record = async () => {
    setSaving(true);
    try {
      await expenseApi.settle(trip.id, { fromUserId: Number(settle.fromUserId), toUserId: Number(settle.toUserId), amount: String(settle.amount), notes: settle.notes || null });
      toast.success('Settlement recorded');
      setSettle(null);
      refresh();
    } catch (e) { toast.error(e); } finally { setSaving(false); }
  };
  const removeSettlement = async (s) => {
    try { await expenseApi.removeSettlement(trip.id, s.id); toast.success('Settlement removed'); refresh(); } catch (e) { toast.error(e); }
  };

  if (balances.loading && !balances.data) return <Loading />;
  if (balances.error) return <ErrorState error={balances.error} onRetry={refresh} />;
  const b = balances.data;
  const fmt = (v) => money(v, b.currency, { decimals: true });
  const people = b.balances.map((x) => ({ value: x.userId, label: x.userName }));

  return (
    <div className="stack">
      <div className="grid-main-side">
        <div className="card">
          <div className="card-header"><h3><HandCoins size={20} style={{ verticalAlign: -3 }} /> Who owes whom</h3>
            {canEdit && <Button variant="primary" onClick={() => setSettle({ fromUserId: user.id, toUserId: b.balances.find((x) => x.userId !== user.id)?.userId || '', amount: '', notes: '' })}>Record settlement</Button>}</div>
          {b.debts.length ? (
            <div className="stack-sm">
              {b.debts.map((d) => (
                <div key={`${d.fromUserId}-${d.toUserId}`} className="room-option" style={{ cursor: 'default' }}>
                  <div className="row"><Avatar name={d.fromUserName} size={34} /><strong>{d.fromUserName}</strong><ArrowRight size={16} className="muted" /><Avatar name={d.toUserName} size={34} /><strong>{d.toUserName}</strong></div>
                  <div className="row"><span className="price">{fmt(d.amount)}</span>
                    {canEdit && (isOwner || d.fromUserId === user.id || d.toUserId === user.id) && <Button size="sm" onClick={() => setSettle({ fromUserId: d.fromUserId, toUserId: d.toUserId, amount: d.amount, notes: '' })}>Settle</Button>}</div>
                </div>
              ))}
            </div>
          ) : <EmptyState icon={CheckCircle2} title="Everyone is settled up 🎉">Shared expenses and settlements balance out.</EmptyState>}
          <p className="xs muted mt-4">Debts are simplified to the fewest payments. All amounts in {b.currency} (expenses in other currencies were converted when recorded).</p>
        </div>
        <div className="card">
          <h3>Balances</h3>
          <div className="stack-sm">
            {b.balances.map((x) => (
              <div key={x.userId} className="between">
                <span className="row"><Avatar name={x.userName} size={30} /> {x.userName}</span>
                <span className="bold" style={{ color: Number(x.net) > 0 ? 'var(--success)' : Number(x.net) < 0 ? 'var(--danger)' : undefined }}>
                  {Number(x.net) > 0 ? 'gets back ' : Number(x.net) < 0 ? 'owes ' : ''}{fmt(Math.abs(Number(x.net)))}
                </span>
              </div>
            ))}
          </div>
        </div>
      </div>

      <div className="card">
        <h3>Breakdown</h3>
        <div className="table-wrap">
          <table className="table">
            <thead><tr><th>Member</th><th className="right">Paid (shared)</th><th className="right">Share owed</th><th className="right">Settlements paid</th><th className="right">Settlements received</th><th className="right">Net</th></tr></thead>
            <tbody>{b.balances.map((x) => (
              <tr key={x.userId}><td>{x.userName}</td><td className="right">{fmt(x.paid)}</td><td className="right">{fmt(x.owed)}</td><td className="right">{fmt(x.settlementsPaid)}</td><td className="right">{fmt(x.settlementsReceived)}</td>
                <td className="right bold" style={{ color: Number(x.net) >= 0 ? 'var(--success)' : 'var(--danger)' }}>{fmt(x.net)}</td></tr>
            ))}</tbody>
          </table>
        </div>
      </div>

      <div className="card">
        <h3>Settlement history</h3>
        {history.data?.length ? (
          <div className="table-wrap"><table className="table">
            <thead><tr><th>From</th><th>To</th><th className="right">Amount</th><th>Notes</th><th>When</th><th /></tr></thead>
            <tbody>{history.data.map((s) => (
              <tr key={s.id}><td>{s.fromUserName}</td><td>{s.toUserName}</td><td className="right bold">{money(s.amount, s.currency, { decimals: true })}</td><td className="small muted">{s.notes}</td><td className="xs">{dateTime(s.settledAt)}</td>
                <td>{isOwner && <button className="btn btn-ghost btn-sm btn-icon" onClick={() => removeSettlement(s)} aria-label="Delete settlement"><Trash2 size={14} /></button>}</td></tr>
            ))}</tbody>
          </table></div>
        ) : <p className="small muted">No settlements recorded yet.</p>}
      </div>

      <Modal open={!!settle} onClose={() => setSettle(null)} title="Record a settlement"
        footer={<><Button onClick={() => setSettle(null)}>Cancel</Button><Button variant="primary" loading={saving} onClick={record}>Record</Button></>}>
        {settle && (
          <div className="form-grid">
            <Select label="Who paid" value={settle.fromUserId} onChange={(e) => setSettle({ ...settle, fromUserId: e.target.value })} options={people} />
            <Select label="Paid to" value={settle.toUserId} onChange={(e) => setSettle({ ...settle, toUserId: e.target.value })} options={people} />
            <Input label={`Amount (${b.currency})`} type="number" min="0.01" step="0.01" value={settle.amount} onChange={(e) => setSettle({ ...settle, amount: e.target.value })} hint="Partial settlements are fine" />
            <Input label="Notes" value={settle.notes} onChange={(e) => setSettle({ ...settle, notes: e.target.value })} placeholder="e.g. UPI, cash" />
          </div>
        )}
      </Modal>
    </div>
  );
}
