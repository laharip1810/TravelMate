import { Link } from 'react-router-dom';
import { CalendarRange, Wallet, Users, CheckCircle2, XCircle } from 'lucide-react';
import { groupApi, miscApi, tripApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useToast } from '../../context/ToastContext';
import { EmptyState, Loading, PageHeader, Progress, StatusBadge } from '../../components/ui/primitives';
import TripPicker from '../../components/trips/TripPicker';
import { dateRange, money, titleCase } from '../../utils/format';

/** /app/itineraries - every trip's timeline, one click away. */
export function ItinerariesHub() {
  return (
    <div className="container">
      <PageHeader eyebrow="Itineraries" title="Day-by-day plans" subtitle="Open a trip to see its animated timeline, planner board, calendar and route." />
      <TripPicker basePath="itinerary" title="" filter={(t) => t.status !== 'CANCELLED'} />
    </div>
  );
}

/** /app/budget - totals across trips, then per-trip charts. */
export function BudgetHub() {
  const { data, loading } = useAsync(() => miscApi.dashboard(), []);
  return (
    <div className="container">
      <PageHeader eyebrow="Budget & expenses" title="Where the money goes" subtitle="Budgets, category allocations, expenses in any currency and fair splits." />
      {loading && !data ? <Loading /> : data && (
        <div className="budget-hero mb-3">
          <div><span className="xs faint">Active trips · spent</span><strong>{money(data.totalSpent, data.reportingCurrency)}</strong></div>
          <div><span className="xs faint">Planned budget</span><strong>{money(data.totalBudget, data.reportingCurrency)}</strong></div>
          <div><span className="xs faint">Remaining</span><strong>{money(data.remaining, data.reportingCurrency)}</strong></div>
          <div className="grow"><Progress value={data.totalBudget > 0 ? (data.totalSpent / data.totalBudget) * 100 : 0} />{data.rateNote && <div className="xs faint mt-1">{data.rateNote}</div>}</div>
        </div>
      )}
      <TripPicker basePath="budget" title="Choose a trip" filter={(t) => t.status !== 'CANCELLED'} />
    </div>
  );
}

/** /app/group - invitations and group trips. */
export function GroupHub() {
  const toast = useToast();
  const invites = useAsync(() => groupApi.myInvitations(), []);
  const trips = useAsync(() => tripApi.list(), []);
  const respond = async (inv, accept) => {
    try { await (accept ? groupApi.accept(inv.id) : groupApi.reject(inv.id)); toast.success(accept ? `Joined ${inv.tripName}` : 'Invitation declined'); invites.reload(); trips.reload(); } catch (e) { toast.error(e); }
  };
  const groupTrips = (trips.data || []).filter((t) => t.memberCount > 1 || t.myRole !== 'OWNER');
  return (
    <div className="container">
      <PageHeader eyebrow="Group travel" title="Travel together, settle up fairly" subtitle="Invitations, shared trips, group notes and who-owes-whom." />
      <section className="mb-3">
        <h3>Invitations</h3>
        {invites.loading && !invites.data ? <Loading /> : !invites.data?.length ? <p className="muted small">No pending invitations.</p> : (
          <div className="stack-sm">
            {invites.data.map((inv) => (
              <div key={inv.id} className="invite">
                <Users size={18} />
                <div className="grow"><strong>{inv.invitedByName}</strong> invited you to <strong>{inv.tripName}</strong> · {inv.destinationName} · {dateRange(inv.startDate, inv.endDate)} · as {titleCase(inv.role)}{inv.message ? <div className="xs muted">“{inv.message}”</div> : null}</div>
                <button className="btn btn-sm btn-primary" onClick={() => respond(inv, true)}><CheckCircle2 size={14} /> Join</button>
                <button className="btn btn-sm btn-ghost" onClick={() => respond(inv, false)}><XCircle size={14} /> Decline</button>
              </div>
            ))}
          </div>
        )}
      </section>
      <section>
        <h3>Shared trips</h3>
        {trips.loading && !trips.data ? <Loading /> : groupTrips.length === 0 ? (
          <EmptyState icon={Users} title="No group trips yet" action={<Link className="btn btn-primary" to="/app/trips">Open a trip and invite friends</Link>}>Invite people from a trip's Group tab - as members (can edit) or viewers (read-only).</EmptyState>
        ) : (
          <div className="ticket-list">
            {groupTrips.map((t) => (
              <div key={t.id} className="ticket static">
                <div className="ticket-body">
                  <div className="xs faint">{t.memberCount} member{t.memberCount === 1 ? '' : 's'} · you are {titleCase(t.myRole)}</div>
                  <div className="bold">{t.name}</div>
                  <div className="small muted">{t.destinationName} · {dateRange(t.startDate, t.endDate)}</div>
                </div>
                <div className="ticket-end">
                  <StatusBadge status={t.status} />
                  <Link className="btn btn-sm" to={`/app/trips/${t.id}/group`}><Users size={14} /> Group</Link>
                  <Link className="btn btn-sm" to={`/app/trips/${t.id}/split`}><Wallet size={14} /> Split</Link>
                  <Link className="btn btn-sm btn-ghost" to={`/app/trips/${t.id}/itinerary`}><CalendarRange size={14} /></Link>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
