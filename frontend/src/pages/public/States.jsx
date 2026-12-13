import { useMemo, useState } from 'react';
import { stateApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { StateCard } from '../../components/trips/Cards';
import { CardSkeletons, ErrorState } from '../../components/ui/primitives';
import MapView from '../../components/maps/MapView';
import { useBase } from '../../hooks/useBase';

const ZONES = ['All', 'North', 'South', 'East', 'West', 'Central', 'Northeast', 'Islands'];

/** All 28 states and 8 union territories, grouped by zone, with an overview map. */
export default function States() {
  const base = useBase();
  const { data, loading, error, reload } = useAsync(() => stateApi.list(), []);
  const [zone, setZone] = useState('All');
  const [type, setType] = useState('ALL');
  const list = useMemo(() => (data || [])
    .filter((s) => zone === 'All' || s.zone === zone)
    .filter((s) => type === 'ALL' || s.regionType === type), [data, zone, type]);
  const points = list.map((s) => ({ type: 'DESTINATION', id: s.id, name: s.name, latitude: s.latitude, longitude: s.longitude,
    subtitle: `${s.destinationCount} places · ${s.regionType === 'STATE' ? 'State' : 'Union territory'}`, link: `${base}/states/${s.slug}` }));
  const total = (data || []).reduce((sum, s) => sum + s.destinationCount, 0);

  return (
    <div>
      <section className="explore-head">
        <div className="container">
          <div className="eyebrow">The whole country</div>
          <h1>28 states. 8 union territories.</h1>
          <p className="muted">{total ? `${total} curated places so far - ` : ''}every region has its own guide with districts, attractions, a map and a suggested route.
            This is a growing dataset, not a list of every attraction in India.</p>
          <div className="row-wrap mt-2">
            <div className="segmented">
              {[['ALL', 'All'], ['STATE', 'States'], ['UNION_TERRITORY', 'Union territories']].map(([v, l]) => (
                <button key={v} className={type === v ? 'active' : ''} onClick={() => setType(v)}>{l}</button>
              ))}
            </div>
            <div className="chip-row" style={{ margin: 0 }}>
              {ZONES.map((z) => <button key={z} className={`chip ${zone === z ? 'active' : ''}`} onClick={() => setZone(z)}>{z}</button>)}
            </div>
          </div>
        </div>
      </section>
      <section className="container">
        {error ? <ErrorState error={error} onRetry={reload} /> : loading ? <CardSkeletons count={8} /> : (
          <div className="grid grid-main-side states-layout">
            <div className="state-grid">{list.map((s) => <StateCard key={s.id} s={s} />)}</div>
            <div className="sticky-side"><MapView height={520} points={points} /><p className="xs faint mt-1">Pins mark each region's approximate centre.</p></div>
          </div>
        )}
      </section>
    </div>
  );
}
