import { useEffect, useMemo, useState } from 'react';
import { useOutletContext } from 'react-router-dom';
import { Pencil, Plus, Receipt, Trash2 } from 'lucide-react';
import { expenseApi, groupApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useToast } from '../../context/ToastContext';
import { useAuth } from '../../context/AuthContext';
import { Alert, Badge, Button, EmptyState, ErrorState, Loading } from '../../components/ui/primitives';
import { ConfirmDialog, Modal } from '../../components/ui/Modal';
import { Input, Select, Textarea, Checkbox } from '../../components/ui/Form';
import { CURRENCIES, EXPENSE_CATEGORIES, CATEGORY_COLORS } from '../../utils/constants';
import { date, money, titleCase, todayIso } from '../../utils/format';

const SPLIT_TYPES = [
  { value: 'NONE', label: 'Not shared (personal)' },
  { value: 'EQUAL', label: 'Split equally with all members' },
  { value: 'SELECTED', label: 'Split equally with selected members' },
  { value: 'CUSTOM', label: 'Custom amounts' },
];

/** Client-side check mirroring the server rule: custom shares must add up to the amount. */
export function customSplitError(amount, shares) {
  const sum = Object.values(shares).reduce((s, v) => s + (Number(v) || 0), 0);
  return Math.abs(sum - Number(amount || 0)) > 0.01 ? `Shares add up to ${sum.toFixed(2)}, expense is ${Number(amount || 0).toFixed(2)}` : null;
}

export default function Expenses() {
  const { trip, canEdit, isOwner, reloadTrip } = useOutletContext();
  const toast = useToast();
  const { user } = useAuth();
  const { data, loading, error, reload } = useAsync(() => expenseApi.list(trip.id), [trip.id]);
  const [members, setMembers] = useState([]);
  const [editing, setEditing] = useState(null);
  const [saving, setSaving] = useState(false);
  const [deleting, setDeleting] = useState(null);
  const [filter, setFilter] = useState('');

  useEffect(() => { groupApi.members(trip.id).then(setMembers).catch(() => {}); }, [trip.id]);
  const splitMembers = members.filter((m) => m.role !== 'VIEWER');

  const blank = () => ({ title: '', category: 'FOOD', amount: '', currency: trip.currency, expenseDate: todayIso(), paidByUserId: user.id, notes: '', splitType: splitMembers.length > 1 ? 'EQUAL' : 'NONE', participantIds: splitMembers.map((m) => m.userId), customShares: {} });
  const fromExpense = (e) => ({
    id: e.id, title: e.title, category: e.category, amount: e.amount, currency: e.currency, expenseDate: e.expenseDate, paidByUserId: e.paidByUserId,
    notes: e.notes || '', splitType: e.splitType, participantIds: e.splits.map((s) => s.userId),
    customShares: Object.fromEntries(e.splits.map((s) => [s.userId, e.currency === e.tripCurrency ? s.shareAmount : (Number(s.shareAmount) / Number(e.exchangeRate)).toFixed(2)])),
  });

  const customError = editing?.splitType === 'CUSTOM' ? customSplitError(editing.amount, editing.customShares) : null;

  const save = async () => {
    if (!editing.title || !editing.amount) { toast.warning('Title and amount are required'); return; }
    if (customError) { toast.warning(customError); return; }
    setSaving(true);
    const body = {
      title: editing.title, category: editing.category, amount: String(editing.amount), currency: editing.currency, expenseDate: editing.expenseDate,
      paidByUserId: Number(editing.paidByUserId), notes: editing.notes || null, splitType: editing.splitType,
      participantIds: editing.splitType === 'SELECTED' ? editing.participantIds : null,
      customShares: editing.splitType === 'CUSTOM' ? Object.entries(editing.customShares).filter(([, v]) => Number(v) > 0).map(([userId, amount]) => ({ userId: Number(userId), amount: String(amount) })) : null,
    };
    try {
      editing.id ? await expenseApi.update(editing.id, body) : await expenseApi.create(trip.id, body);
      toast.success(editing.id ? 'Expense updated' : 'Expense added');
      setEditing(null);
      reload();
      reloadTrip();
    } catch (e) { toast.error(e); } finally { setSaving(false); }
  };

  const remove = async () => {
    try { await expenseApi.remove(deleting.id); toast.success('Expense deleted'); setDeleting(null); reload(); reloadTrip(); } catch (e) { toast.error(e); }
  };

  const rows = useMemo(() => (data || []).filter((e) => !filter || e.category === filter), [data, filter]);
  const total = rows.reduce((s, e) => s + Number(e.amountInTripCurrency), 0);

  if (loading && !data) return <Loading />;
  if (error) return <ErrorState error={error} onRetry={reload} />;

  return (
    <div className="stack">
      <div className="between">
        <div className="row-wrap">
          <button className={`chip ${!filter ? 'active' : ''}`} onClick={() => setFilter('')}>All</button>
          {EXPENSE_CATEGORIES.map((c) => <button key={c} className={`chip ${filter === c ? 'active' : ''}`} onClick={() => setFilter(c)}>{titleCase(c)}</button>)}
        </div>
        {canEdit && <Button variant="primary" icon={Plus} onClick={() => setEditing(blank())}>Add expense</Button>}
      </div>

      {rows.length ? (
        <div className="table-wrap">
          <table className="table">
            <thead><tr><th>Expense</th><th>Date</th><th>Paid by</th><th>Split</th><th className="right">Amount</th><th className="right">In {trip.currency}</th><th /></tr></thead>
            <tbody>
              {rows.map((e) => {
                const canChange = canEdit && (isOwner || e.paidByUserId === user.id);
                return (
                  <tr key={e.id}>
                    <td><div className="row"><i style={{ width: 8, height: 32, borderRadius: 4, background: CATEGORY_COLORS[e.category], display: 'inline-block' }} />
                      <div><div className="bold">{e.title}</div><div className="xs muted">{titleCase(e.category)}{e.bookingRecordId ? ' · from booking' : ''}{e.notes ? ` · ${e.notes}` : ''}</div></div></div></td>
                    <td className="nowrap">{date(e.expenseDate)}</td>
                    <td>{e.paidByName}</td>
                    <td>{e.splitType === 'NONE' ? <span className="xs muted">Personal</span> : <Badge tone="teal">{titleCase(e.splitType)} · {e.splits.length}</Badge>}</td>
                    <td className="right nowrap bold">{money(e.amount, e.currency, { decimals: true })}</td>
                    <td className="right nowrap">{money(e.amountInTripCurrency, e.tripCurrency, { decimals: true })}
                      {e.currency !== e.tripCurrency && <div className="xs muted" title={`Rate ${e.exchangeRate} at ${e.rateTimestamp}`}>@ {Number(e.exchangeRate).toFixed(4)} · {titleCase(e.rateSource)}</div>}</td>
                    <td className="nowrap">{canChange && <>
                      <button className="btn btn-ghost btn-sm btn-icon" onClick={() => setEditing(fromExpense(e))} aria-label="Edit"><Pencil size={14} /></button>
                      <button className="btn btn-ghost btn-sm btn-icon" onClick={() => setDeleting(e)} aria-label="Delete"><Trash2 size={14} /></button></>}</td>
                  </tr>
                );
              })}
            </tbody>
            <tfoot><tr><td colSpan={5} className="right bold">Total</td><td className="right bold nowrap">{money(total, trip.currency, { decimals: true })}</td><td /></tr></tfoot>
          </table>
        </div>
      ) : <EmptyState icon={Receipt} title="No expenses recorded" action={canEdit && <Button variant="primary" onClick={() => setEditing(blank())}>Add the first expense</Button>}>Track spending in any currency — TravelMate converts it into {trip.currency}.</EmptyState>}

      <Modal open={!!editing} onClose={() => setEditing(null)} title={editing?.id ? 'Edit expense' : 'Add expense'} size="lg"
        footer={<><Button onClick={() => setEditing(null)}>Cancel</Button><Button variant="primary" loading={saving} onClick={save}>Save expense</Button></>}>
        {editing && (
          <div className="stack">
            <div className="form-grid">
              <Input className="full" label="Title" value={editing.title} onChange={(e) => setEditing({ ...editing, title: e.target.value })} required />
              <Select label="Category" value={editing.category} onChange={(e) => setEditing({ ...editing, category: e.target.value })} options={EXPENSE_CATEGORIES.map((c) => ({ value: c, label: titleCase(c) }))} />
              <Input label="Date" type="date" value={editing.expenseDate} onChange={(e) => setEditing({ ...editing, expenseDate: e.target.value })} />
              <Input label="Amount" type="number" min="0.01" step="0.01" value={editing.amount} onChange={(e) => setEditing({ ...editing, amount: e.target.value })} required />
              <Select label="Currency" value={editing.currency} onChange={(e) => setEditing({ ...editing, currency: e.target.value })} options={CURRENCIES} hint={editing.currency !== trip.currency ? `Converted to ${trip.currency} at the current rate` : undefined} />
              <Select label="Paid by" value={editing.paidByUserId} onChange={(e) => setEditing({ ...editing, paidByUserId: e.target.value })} options={members.map((m) => ({ value: m.userId, label: m.fullName }))} />
              <Select label="Split" value={editing.splitType} onChange={(e) => setEditing({ ...editing, splitType: e.target.value })} options={SPLIT_TYPES} />
            </div>
            {editing.splitType === 'SELECTED' && (
              <div className="row-wrap">{splitMembers.map((m) => (
                <Checkbox key={m.userId} label={m.fullName} checked={editing.participantIds.includes(m.userId)}
                  onChange={(e) => setEditing({ ...editing, participantIds: e.target.checked ? [...editing.participantIds, m.userId] : editing.participantIds.filter((x) => x !== m.userId) })} />
              ))}</div>
            )}
            {editing.splitType === 'EQUAL' && editing.amount && <Alert tone="info">Each of {splitMembers.length} members pays about {money(Number(editing.amount) / Math.max(1, splitMembers.length), editing.currency, { decimals: true })}.</Alert>}
            {editing.splitType === 'CUSTOM' && (
              <div className="stack-sm">
                {splitMembers.map((m) => (
                  <div key={m.userId} className="between"><span>{m.fullName}</span>
                    <input className="input" style={{ maxWidth: 180, height: 38 }} type="number" min="0" step="0.01" value={editing.customShares[m.userId] ?? ''} aria-label={`${m.fullName} share`}
                      onChange={(e) => setEditing({ ...editing, customShares: { ...editing.customShares, [m.userId]: e.target.value } })} /></div>
                ))}
                {customError ? <span className="field-error">{customError}</span> : <span className="xs" style={{ color: 'var(--success)' }}>Shares add up ✓</span>}
              </div>
            )}
            <Textarea label="Notes" rows={2} value={editing.notes} onChange={(e) => setEditing({ ...editing, notes: e.target.value })} />
          </div>
        )}
      </Modal>
      <ConfirmDialog open={!!deleting} danger title="Delete expense?" message={`"${deleting?.title}" will be removed and balances recalculated.`} confirmLabel="Delete" onClose={() => setDeleting(null)} onConfirm={remove} />
    </div>
  );
}
