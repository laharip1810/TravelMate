import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { Navigation, Ruler, Crosshair } from 'lucide-react';
import { miscApi, stateApi, tripApi } from '../../api';
import MapView, { MapLegend } from '../../components/maps/MapView';
import { Alert } from '../../components/ui/primitives';
import { haversineKm } from '../../utils/geo';
import { mapsDirections } from '../../utils/maps';

/** Geography-first view: India's destinations, a state, or one of your trips - plus a distance tool. */
export default function MapsHub() {
  const [mode, setMode] = useState('india');
  const [states, setStates] = useState([]);
  const [trips, setTrips] = useState([]);
  const [state, setState] = useState('telangana');
  const [tripId, setTripId] = useState('');
  const [points, setPoints] = useState([]);
  const [picked, setPicked] = useState([]);
  const [selected, setSelected] = useState(null);

  useEffect(() => { stateApi.list().then(setStates).catch(() => {}); tripApi.list().then(setTrips).catch(() => {}); }, []);
  useEffect(() => {
    setSelected(null);
    const load = mode === 'india' ? miscApi.points({})
      : mode === 'state' ? miscApi.points({ state })
        : tripId ? tripApi.map(tripId) : Promise.resolve([]);
    load.then(setPoints).catch(() => setPoints([]));
  }, [mode, state, tripId]);

  const enriched = useMemo(() => points.map((p) => ({ ...p, extra: <button className="btn btn-sm mt-1" onClick={() => setSelected(p)}>Measure from here</button> })), [points]);
  const distance = picked.length === 2 ? haversineKm(picked[0][0], picked[0][1], picked[1][0], picked[1][1]) : null;

  return (
    <div className="maps-hub">
      <aside className="maps-panel">
        <div className="eyebrow">Maps</div>
        <h2>See it on the map</h2>
        <div className="segmented mb-2">
          <button className={mode === 'india' ? 'active' : ''} onClick={() => setMode('india')}>All India</button>
          <button className={mode === 'state' ? 'active' : ''} onClick={() => setMode('state')}>By state</button>
          <button className={mode === 'trip' ? 'active' : ''} onClick={() => setMode('trip')}>My trip</button>
        </div>
        {mode === 'state' && (
          <select className="input select mb-2" value={state} onChange={(e) => setState(e.target.value)} aria-label="State">
            {states.map((s) => <option key={s.id} value={s.slug}>{s.name}</option>)}
          </select>
        )}
        {mode === 'trip' && (
          <select className="input select mb-2" value={tripId} onChange={(e) => setTripId(e.target.value)} aria-label="Trip">
            <option value="">Choose a trip…</option>
            {trips.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
          </select>
        )}
        <p className="small muted">{points.length} place{points.length === 1 ? '' : 's'} shown. Click a pin for details and Google Maps directions.</p>
        <MapLegend />

        <div className="card card-soft mt-2">
          <div className="row mb-1"><Ruler size={16} /><strong>Distance tool</strong></div>
          <p className="xs muted">Click two points on the map. The result is a straight-line distance, not a road distance.</p>
          {picked.length > 0 && <p className="small">Points: {picked.length}/2</p>}
          {distance !== null && (
            <>
              <div className="figure-value">{distance.toFixed(1)} km</div>
              <a className="btn btn-sm mt-1" href={mapsDirections(`${picked[1][0]},${picked[1][1]}`, `${picked[0][0]},${picked[0][1]}`, 'driving')} target="_blank" rel="noreferrer"><Navigation size={14} /> Road route in Google Maps</a>
            </>
          )}
          {picked.length > 0 && <button className="btn btn-sm btn-ghost mt-1" onClick={() => setPicked([])}><Crosshair size={14} /> Reset</button>}
        </div>
        {selected && (
          <Alert tone="info" className="mt-2">From <strong>{selected.name}</strong>: click anywhere on the map to measure.</Alert>
        )}
        {mode === 'trip' && !tripId && <p className="small muted mt-2">Or open a trip and use its <Link to="/app/trips">Map tab</Link>.</p>}
      </aside>
      <div className="maps-canvas">
        <MapView height="100%" points={[...enriched, ...picked.map((p, i) => ({ type: 'ME', id: `p${i}`, name: `Point ${i + 1}`, latitude: p[0], longitude: p[1] }))]}
          connectOrder={mode === 'trip'}
          onMapClick={(ll) => setPicked((prev) => {
            const base = selected ? [[Number(selected.latitude), Number(selected.longitude)]] : prev;
            if (selected) setSelected(null);
            return base.length >= 2 ? [ll] : [...base, ll];
          })} />
      </div>
    </div>
  );
}
