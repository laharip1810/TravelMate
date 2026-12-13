import { useState } from 'react';
import { Link, useNavigate, useOutletContext } from 'react-router-dom';
import { Archive, CalendarDays, Copy, MessageCircle, Send, Trash2, Users, Wallet, Sparkles, Trash } from 'lucide-react';
import { activityApi, expenseApi, groupApi, tripApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useToast } from '../../context/ToastContext';
import { useAuth } from '../../context/AuthContext';
import { Avatar, Badge, Button, EmptyState, Progress, StatCard } from '../../components/ui/primitives';
import { ConfirmDialog } from '../../components/ui/Modal';
import { Select, Textarea, Checkbox } from '../../components/ui/Form';
import { ActivityCard } from '../../components/trips/Cards';
import AddToItineraryModal from '../../components/trips/AddToItineraryModal';
import { TRIP_STATUSES } from '../../utils/constants';
import { money, relative, titleCase } from '../../utils/format';

export default function TripOverview() {
  const { trip, canEdit, isOwner, reloadTrip } = useOutletContext();
  const navigate = useNavigate();
  const toast = useToast();
  const { user } = useAuth();
  const budget = useAsync(() => expenseApi.budget(trip.id), [trip.id]);
  const comments = useAsync(() => groupApi.comments(trip.id), [trip.id]);
  const recos = useAsync(() => activityApi.recommendations({ tripId: trip.id, limit: 6 }), [trip.id]);
  const [comment, setComment] = useState('');
  const [suggestion, setSuggestion] = useState(false);
  const [confirm, setConfirm] = useState(null);
  const [busy, setBusy] = useState(false);
  const [adding, setAdding] = useState(null);

  const act = async (fn, msg, after) => {
    setBusy(true);
    try { const r = await fn(); toast.success(msg); after?.(r); } catch (e) { toast.error(e); } finally { setBusy(false); setConfirm(null); }
  };

  const postComment = async (e) => {
    e.preventDefault();
    if (!comment.trim()) return;
    try { await groupApi.comment(trip.id, { content: comment, suggestion }); setComment(''); setSuggestion(false); comments.reload(); } catch (err) { toast.error(err); }
  };

  const b = budget.data;
  return (
    <div className="stack">
      <div className="figure-row">
        <StatCard icon={CalendarDays} label="Trip length" value={`${trip.durationDays} days`} />
        <StatCard icon={Users} tone="navy" label="Members" value={trip.memberCount} hint={`${trip.travellerCount} travellers planned`} />
        <StatCard icon={Wallet} tone="gold" label="Budget" value={money(trip.totalBudget, trip.currency)} />
        <StatCard icon={Wallet} tone="rose" label="Spent" value={money(trip.totalSpent, trip.currency)} hint={b ? `${b.utilizationPercent}% used` : undefined} />
      </div>

      <div className="grid grid-main-side">
        <div className="stack">
          {b && (
            <div className="card">
              <div className="card-title"><h3>Budget health</h3><Link to="budget" className="small bold" style={{ color: 'var(--teal-600)' }}>Details</Link></div>
              <Progress value={b.utilizationPercent} />
              <div className="between mt-2 small"><span className="muted">Spent {money(b.totalSpent, b.currency)}</span><span className="bold">Remaining {money(b.remaining, b.currency)}</span></div>
              {b.warnings.map((w) => <div key={w} className="xs mt-2" style={{ color: 'var(--terracotta)' }}>⚠ {w}</div>)}
            </div>
          )}

          <div>
            <div className="section-head"><h2><Sparkles size={22} style={{ verticalAlign: -3 }} /> Recommended for this trip</h2><Link to={`/app/activities?tripId=${trip.id}`} className="btn btn-sm">More ideas</Link></div>
            {recos.data?.length ? (
              <div className="grid-auto">{recos.data.slice(0, 6).map((r) => <ActivityCard key={r.activity.id} a={r.activity} reasons={r.reasons} score={r.score} onAdd={canEdit ? setAdding : undefined} />)}</div>
            ) : <div className="card"><EmptyState title="No recommendations yet">Choose a catalogue destination to get tailored activity suggestions.</EmptyState></div>}
          </div>
        </div>

        <div className="stack">
          <div className="card">
            <h4>Trip details</h4>
            <dl className="kv">
              <dt>Owner</dt><dd>{trip.ownerName}</dd>
              <dt>Style</dt><dd>{titleCase(trip.travelStyle) || '—'}</dd>
              <dt>Visibility</dt><dd>{titleCase(trip.visibility)}</dd>
              <dt>Currency</dt><dd>{trip.currency}</dd>
            </dl>
            {trip.interests?.length > 0 && <div className="row-wrap mt-2">{trip.interests.map((i) => <Badge key={i} tone="teal">{titleCase(i)}</Badge>)}</div>}
            {trip.notes && <p className="small muted mt-2" style={{ whiteSpace: 'pre-wrap' }}>{trip.notes}</p>}
            {canEdit && (
              <Select label="Status" className="mt-2" value={trip.status} onChange={(e) => act(() => tripApi.setStatus(trip.id, e.target.value), 'Status updated', reloadTrip)}
                options={TRIP_STATUSES.map((s) => ({ value: s, label: titleCase(s) }))} />
            )}
            <div className="row-wrap mt-2">
              <Button size="sm" icon={Copy} loading={busy} onClick={() => act(() => tripApi.duplicate(trip.id), 'Trip duplicated', (t) => navigate(`/app/trips/${t.id}`))}>Duplicate</Button>
              {isOwner && <Button size="sm" icon={Archive} onClick={() => act(() => tripApi.archive(trip.id, !trip.archived), trip.archived ? 'Trip restored' : 'Trip archived', reloadTrip)}>{trip.archived ? 'Unarchive' : 'Archive'}</Button>}
              {isOwner && <Button size="sm" variant="danger" icon={Trash2} onClick={() => setConfirm('delete')}>Delete</Button>}
            </div>
          </div>

          <div className="card">
            <div className="card-title"><h4><MessageCircle size={18} style={{ verticalAlign: -3 }} /> Comments & suggestions</h4></div>
            <form onSubmit={postComment} className="stack-sm mb-2">
              <Textarea placeholder="Share an idea with the group…" value={comment} onChange={(e) => setComment(e.target.value)} rows={2} maxLength={2000} />
              <div className="between"><Checkbox label="Mark as suggestion" checked={suggestion} onChange={(e) => setSuggestion(e.target.checked)} /><Button size="sm" variant="primary" icon={Send} type="submit">Post</Button></div>
            </form>
            <div className="stack">
              {comments.data?.map((c) => (
                <div key={c.id} className="row" style={{ alignItems: 'flex-start' }}>
                  <Avatar name={c.userName} url={c.avatarUrl} size={32} />
                  <div className="grow">
                    <div className="between"><span className="small bold">{c.userName} {c.suggestion && <Badge tone="gold">Suggestion</Badge>}</span>
                      {(c.userId === user?.id || isOwner) && <button className="btn btn-ghost btn-sm" aria-label="Delete comment" onClick={() => groupApi.removeComment(trip.id, c.id).then(comments.reload)}><Trash size={12} /></button>}
                    </div>
                    {c.activityName && <div className="xs" style={{ color: 'var(--teal-600)' }}>Activity: {c.activityName}</div>}
                    <div className="small">{c.content}</div>
                    <div className="xs muted">{relative(c.createdAt)}</div>
                  </div>
                </div>
              ))}
              {comments.data?.length === 0 && <p className="small muted">No comments yet.</p>}
            </div>
          </div>
        </div>
      </div>

      <AddToItineraryModal activity={adding} tripId={trip.id} onClose={() => setAdding(null)} />
      <ConfirmDialog open={confirm === 'delete'} danger title="Delete this trip?" confirmLabel="Delete trip" loading={busy}
        message="This permanently removes the trip, its itinerary, expenses and comments for all members."
        onClose={() => setConfirm(null)} onConfirm={() => act(() => tripApi.remove(trip.id), 'Trip deleted', () => navigate('/app/trips'))} />
    </div>
  );
}
