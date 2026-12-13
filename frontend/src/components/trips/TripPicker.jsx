import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Briefcase, ArrowRight } from 'lucide-react';
import { tripApi } from '../../api';
import { EmptyState, Loading, StatusBadge } from '../ui/primitives';
import WikiImage from '../media/WikiImage';
import { dateRange } from '../../utils/format';

/** For hub pages (Budget, Itineraries, Maps, Group) that work on one trip: a visual trip chooser. */
export default function TripPicker({ basePath, title = 'Choose a trip', filter }) {
  const [trips, setTrips] = useState(null);
  useEffect(() => { tripApi.list().then(setTrips).catch(() => setTrips([])); }, []);
  if (!trips) return <Loading />;
  const list = filter ? trips.filter(filter) : trips;
  if (!list.length) {
    return (
      <EmptyState icon={Briefcase} title="No trips yet" action={<Link className="btn btn-primary" to="/app/trips/new">Plan a trip</Link>}>
        Create a trip first - then its {basePath === 'itinerary' ? 'timeline' : basePath} lives here.
      </EmptyState>
    );
  }
  return (
    <div>
      {title && <h3 className="mb-2">{title}</h3>}
      <div className="ticket-list">
        {list.map((t) => (
          <Link key={t.id} to={`/app/trips/${t.id}/${basePath}`} className="ticket">
            <WikiImage title={t.wikipediaTitle} src={t.coverImage} name={t.destinationName} className="ticket-img" credit={false} />
            <div className="ticket-body">
              <div className="xs faint">{t.stateName || 'Custom destination'}</div>
              <div className="bold">{t.name}</div>
              <div className="small muted">{t.destinationName} · {dateRange(t.startDate, t.endDate)}</div>
            </div>
            <div className="ticket-end"><StatusBadge status={t.status} /><ArrowRight size={18} /></div>
          </Link>
        ))}
      </div>
    </div>
  );
}
