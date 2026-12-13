import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Briefcase, Plus } from 'lucide-react';
import { tripApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { CardSkeletons, EmptyState, ErrorState, PageHeader, Tabs } from '../../components/ui/primitives';
import { Checkbox } from '../../components/ui/Form';
import { TripCard } from '../../components/trips/Cards';

const TABS = [
  { value: 'ALL', label: 'All' }, { value: 'PLANNING', label: 'Planning' }, { value: 'UPCOMING', label: 'Upcoming' },
  { value: 'ONGOING', label: 'Ongoing' }, { value: 'COMPLETED', label: 'Completed' }, { value: 'CANCELLED', label: 'Cancelled' },
];

export default function MyTrips() {
  const [tab, setTab] = useState('ALL');
  const [archived, setArchived] = useState(false);
  const { data, loading, error, reload } = useAsync(() => tripApi.list({ includeArchived: archived }), [archived]);
  const trips = (data || []).filter((t) => tab === 'ALL' || t.status === tab);

  return (
    <div className="container">
      <PageHeader eyebrow="Trips" title="My trips" subtitle="Every journey you own or have been invited to."
        actions={<Link to="/app/trips/new" className="btn btn-primary"><Plus size={16} /> Create trip</Link>} />
      <div className="between mb-3">
        <Tabs tabs={TABS} value={tab} onChange={setTab} />
        <Checkbox label="Show archived" checked={archived} onChange={(e) => setArchived(e.target.checked)} />
      </div>
      {error ? <ErrorState error={error} onRetry={reload} /> : loading && !data ? <CardSkeletons count={3} /> : trips.length ? (
        <div className="pass-grid">{trips.map((t) => <TripCard key={t.id} t={t} />)}</div>
      ) : (
        <EmptyState icon={Briefcase} title="No trips here yet" action={<Link to="/app/trips/new" className="btn btn-primary">Plan your first trip</Link>}>
          Create a trip to start building your itinerary, budget and bookings.
        </EmptyState>
      )}
    </div>
  );
}
