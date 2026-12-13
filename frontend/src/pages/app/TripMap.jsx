import { useOutletContext } from 'react-router-dom';
import { MapPinned, Route, Navigation } from 'lucide-react';
import { tripApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { EmptyState, ErrorState, Loading } from '../../components/ui/primitives';
import MapView, { MapLegend } from '../../components/maps/MapView';

/** Trip geography: numbered itinerary stops, stays and Google Maps routes per day. */
export default function TripMap() {
  const { trip } = useOutletContext();
  const { data, loading, error, reload } = useAsync(() => tripApi.map(trip.id), [trip.id]);
  const whole = useAsync(() => tripApi.route(trip.id), [trip.id]);
  const days = Array.from({ length: trip.durationDays }, (_, i) => i + 1);
  if (loading && !data) return <Loading />;
  if (error) return <ErrorState error={error} onRetry={reload} />;
  const stops = data.filter((p) => p.type === 'ITINERARY');
  return (
    <div className="grid grid-main-side">
      <div className="stack">
        {data.length ? (
          <>
            <MapView points={data} connectOrder height={520} />
            <MapLegend />
            <p className="xs faint">Numbered pins follow your itinerary order. Dashed connectors show order only - not roads. Use the route links for real directions.</p>
          </>
        ) : <EmptyState icon={MapPinned} title="Nothing to map yet">Add itinerary stops with coordinates (stops added from attractions use the place name in Google Maps instead).</EmptyState>}
      </div>
      <aside className="stack">
        <div className="card">
          <div className="card-title"><h3><Route size={18} /> Routes in Google Maps</h3></div>
          {whole.data?.routeUrl
            ? <a className="btn btn-primary btn-block" href={whole.data.routeUrl} target="_blank" rel="noreferrer"><Route size={16} /> Whole trip ({whole.data.stops} stops)</a>
            : <p className="small muted">{whole.data?.notice || 'Add stops with a location to build a route.'}</p>}
          <div className="stack-sm mt-2">
            {days.map((d) => <DayRoute key={d} tripId={trip.id} day={d} />)}
          </div>
          {whole.data?.notice && whole.data.routeUrl && <p className="xs faint mt-1">{whole.data.notice}</p>}
        </div>
        {stops.length > 0 && (
          <div className="card">
            <h3>Stops</h3>
            <ul className="list-reset stack-sm">
              {stops.map((s) => (
                <li key={s.id} className="between small">
                  <span><strong>{s.name}</strong><div className="xs faint">{s.subtitle}</div></span>
                  {s.directionsUrl && <a className="btn btn-sm btn-ghost" href={s.directionsUrl} target="_blank" rel="noreferrer" aria-label={`Directions to ${s.name}`}><Navigation size={14} /></a>}
                </li>
              ))}
            </ul>
          </div>
        )}
      </aside>
    </div>
  );
}

function DayRoute({ tripId, day }) {
  const { data } = useAsync(() => tripApi.route(tripId, day), [tripId, day]);
  if (!data) return null;
  return (
    <div className="between small">
      <span>Day {day} <span className="faint">· {data.stops} stop{data.stops === 1 ? '' : 's'}</span></span>
      {data.routeUrl ? <a className="btn btn-sm" href={data.routeUrl} target="_blank" rel="noreferrer">Open route</a> : <span className="xs faint">No located stops</span>}
    </div>
  );
}
