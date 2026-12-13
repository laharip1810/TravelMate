import { NavLink, Outlet, useParams, Link } from 'react-router-dom';
import { CalendarDays, LayoutGrid, Ticket, Map, PieChart, Receipt, Users, Wallet, Pencil, ArrowLeft, MapPin } from 'lucide-react';
import { tripApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { ErrorState, Loading, StatusBadge, Badge } from '../ui/primitives';
import WikiImage from '../media/WikiImage';
import { dateRange, titleCase, daysUntil, money } from '../../utils/format';

/** Trip workspace: cinematic header + workspace tabs. Child pages receive the trip via Outlet context. */
export default function TripShell() {
  const { id } = useParams();
  const { data: trip, loading, error, reload, setData } = useAsync(() => tripApi.get(id), [id]);
  if (loading && !trip) return <Loading />;
  if (error) return <div className="container mt-3"><ErrorState error={error} onRetry={reload} /></div>;
  const canEdit = trip.myRole === 'OWNER' || trip.myRole === 'MEMBER';
  const until = daysUntil(trip.startDate);
  const links = [
    { to: '', label: 'Overview', icon: LayoutGrid, end: true },
    { to: 'itinerary', label: 'Itinerary', icon: CalendarDays },
    { to: 'bookings', label: 'Bookings', icon: Ticket },
    { to: 'budget', label: 'Budget', icon: PieChart },
    { to: 'expenses', label: 'Expenses', icon: Receipt },
    { to: 'split', label: 'Split', icon: Wallet },
    { to: 'group', label: 'Group', icon: Users },
    { to: 'map', label: 'Map', icon: Map },
  ];
  return (
    <div>
      <section className="workspace-hero">
        <WikiImage title={trip.wikipediaTitle} src={trip.coverImage} name={trip.destinationName} eager bare />
        <div className="container workspace-hero-inner">
          <Link to="/app/trips" className="back-link"><ArrowLeft size={15} /> All trips</Link>
          <div className="between" style={{ alignItems: 'flex-end' }}>
            <div>
              <div className="row-wrap mb-1">
                <StatusBadge status={trip.status} />
                {trip.myRole && <Badge tone="glass">{titleCase(trip.myRole)}</Badge>}
                {trip.archived && <Badge tone="glass">Archived</Badge>}
              </div>
              <h1>{trip.name}</h1>
              <div className="workspace-facts">
                <span><MapPin size={15} /> {trip.destinationName}{trip.stateName ? `, ${trip.stateName}` : ''}</span>
                <span><CalendarDays size={15} /> {dateRange(trip.startDate, trip.endDate)} · {trip.durationDays} days</span>
                <span><Users size={15} /> {trip.travellerCount} traveller{trip.travellerCount > 1 ? 's' : ''}</span>
                <span><Wallet size={15} /> {money(trip.totalSpent, trip.currency)} of {money(trip.totalBudget, trip.currency)}</span>
              </div>
            </div>
            <div className="row-wrap">
              {(trip.status === 'UPCOMING' || trip.status === 'PLANNING') && until >= 0 && (
                <div className="countdown"><strong>{until}</strong><span>day{until === 1 ? '' : 's'} to go</span></div>
              )}
              {canEdit && <Link to={`/app/trips/${trip.id}/edit`} className="btn btn-light"><Pencil size={16} /> Edit</Link>}
            </div>
          </div>
        </div>
      </section>
      <div className="workspace-tabs">
        <div className="container">
          <nav className="underline-tabs" aria-label="Trip workspace">
            {links.map((l) => (
              <NavLink key={l.to} to={l.to} end={l.end}><l.icon /> {l.label}</NavLink>
            ))}
          </nav>
        </div>
      </div>
      <div className="container workspace-body">
        <Outlet context={{ trip, canEdit, isOwner: trip.myRole === 'OWNER', reloadTrip: reload, setTrip: setData }} />
      </div>
    </div>
  );
}
