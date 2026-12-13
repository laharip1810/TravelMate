import { useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Search, SlidersHorizontal, X, MapPinned, LayoutGrid } from 'lucide-react';
import { destinationApi, stateApi, miscApi } from '../../api';
import { useAsync, useDebounce } from '../../hooks/useAsync';
import { useFavourites } from '../../hooks/useFavourites';
import { DestinationCard } from '../../components/trips/Cards';
import { CardSkeletons, EmptyState, ErrorState, Pagination } from '../../components/ui/primitives';
import MapView from '../../components/maps/MapView';
import { DESTINATION_CATEGORIES, MONTHS, TRAVEL_STYLES } from '../../utils/constants';

const BUDGETS = [
  { value: '', label: 'Any budget' },
  { value: '2000', label: 'Up to ₹2,000 / day' },
  { value: '3500', label: 'Up to ₹3,500 / day' },
  { value: '6000', label: 'Up to ₹6,000 / day' },
];

/** Destination explorer: India by state, district, category, budget, season, duration and travel style. */
export default function Explore({ inApp }) {
  const [params, setParams] = useSearchParams();
  const [q, setQ] = useState(params.get('q') || '');
  const debouncedQ = useDebounce(q);
  const [view, setView] = useState('grid');
  const [showFilters, setShowFilters] = useState(false);
  const fav = useFavourites('DESTINATION');
  const f = useMemo(() => ({
    state: params.get('state') || '',
    districtId: params.get('districtId') || '',
    category: params.get('category') || '',
    maxBudget: params.get('maxBudget') || '',
    month: params.get('month') || '',
    maxDays: params.get('maxDays') || '',
    travelStyle: params.get('travelStyle') || '',
    sort: params.get('sort') || 'popularity',
    page: Number(params.get('page') || 0),
  }), [params]);

  const [states, setStates] = useState([]);
  const [districts, setDistricts] = useState([]);
  useEffect(() => { stateApi.list().then(setStates).catch(() => {}); }, []);
  useEffect(() => {
    if (!f.state) { setDistricts([]); return; }
    stateApi.districts(f.state).then(setDistricts).catch(() => setDistricts([]));
  }, [f.state]);

  const set = (key, value) => {
    const next = new URLSearchParams(params);
    value ? next.set(key, value) : next.delete(key);
    if (key === 'state') next.delete('districtId');
    if (key !== 'page') next.delete('page');
    setParams(next, { replace: true });
  };
  useEffect(() => { if ((params.get('q') || '') !== debouncedQ) set('q', debouncedQ); }, [debouncedQ]); // eslint-disable-line

  const sortParams = f.sort === 'budget-asc' ? { sort: 'budget', direction: 'asc' }
    : f.sort === 'budget-desc' ? { sort: 'budget', direction: 'desc' }
      : f.sort === 'name' ? { sort: 'name', direction: 'asc' } : { sort: 'popularity' };
  const query = { q: params.get('q'), ...f, ...sortParams, size: view === 'map' ? 60 : 12 };
  const { data, loading, error, reload } = useAsync(() => destinationApi.search(query), [params.toString(), view]);
  const { data: points } = useAsync(() => (view === 'map' ? miscApi.points({ state: f.state || undefined }) : Promise.resolve([])), [view, f.state]);

  const activeCount = ['state', 'districtId', 'category', 'maxBudget', 'month', 'maxDays', 'travelStyle'].filter((k) => f[k]).length;
  const stateName = states.find((s) => s.slug === f.state)?.name;
  const visibleIds = new Set((data?.content || []).map((d) => d.id));

  return (
    <div className={inApp ? '' : 'explore-page'}>
      <section className="explore-head">
        <div className="container">
          <div className="eyebrow">Discover</div>
          <h1>{stateName ? `Explore ${stateName}` : 'Explore India'}</h1>
          <p className="muted">Real places across 28 states and 8 union territories. Budgets are TravelMate estimates; check timings and fees locally.</p>
          <div className="explore-search">
            <div className="input-icon grow"><Search /><input className="input" value={q} onChange={(e) => setQ(e.target.value)} placeholder="Search a place, state, district or theme…" aria-label="Search destinations" /></div>
            <button className="btn" onClick={() => setShowFilters((v) => !v)} aria-expanded={showFilters}><SlidersHorizontal size={16} /> Filters{activeCount ? ` (${activeCount})` : ''}</button>
            <div className="segmented">
              <button className={view === 'grid' ? 'active' : ''} onClick={() => setView('grid')}><LayoutGrid size={14} /> Grid</button>
              <button className={view === 'map' ? 'active' : ''} onClick={() => setView('map')}><MapPinned size={14} /> Map</button>
            </div>
          </div>
          <div className="chip-row">
            <button className={`chip ${!f.category ? 'active' : ''}`} onClick={() => set('category', '')}>All</button>
            {DESTINATION_CATEGORIES.map((c) => (
              <button key={c} className={`chip ${f.category === c ? 'active' : ''}`} onClick={() => set('category', f.category === c ? '' : c)}>{c}</button>
            ))}
          </div>
          {showFilters && (
            <div className="filter-panel">
              <label className="field"><span className="field-label">State / UT</span>
                <select className="select input" value={f.state} onChange={(e) => set('state', e.target.value)}>
                  <option value="">All of India</option>
                  <optgroup label="States">{states.filter((s) => s.regionType === 'STATE').map((s) => <option key={s.id} value={s.slug}>{s.name}</option>)}</optgroup>
                  <optgroup label="Union territories">{states.filter((s) => s.regionType === 'UNION_TERRITORY').map((s) => <option key={s.id} value={s.slug}>{s.name}</option>)}</optgroup>
                </select>
              </label>
              <label className="field"><span className="field-label">District</span>
                <select className="select input" value={f.districtId} onChange={(e) => set('districtId', e.target.value)} disabled={!districts.length}>
                  <option value="">{f.state ? 'All districts' : 'Choose a state first'}</option>
                  {districts.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
                </select>
              </label>
              <label className="field"><span className="field-label">Daily budget (estimate)</span>
                <select className="select input" value={f.maxBudget} onChange={(e) => set('maxBudget', e.target.value)}>{BUDGETS.map((b) => <option key={b.value} value={b.value}>{b.label}</option>)}</select>
              </label>
              <label className="field"><span className="field-label">Travel month</span>
                <select className="select input" value={f.month} onChange={(e) => set('month', e.target.value)}>
                  <option value="">Any time</option>{MONTHS.map((m, i) => <option key={m} value={i + 1}>{m} (in season)</option>)}
                </select>
              </label>
              <label className="field"><span className="field-label">Trip length</span>
                <select className="select input" value={f.maxDays} onChange={(e) => set('maxDays', e.target.value)}>
                  <option value="">Any length</option><option value="1">Day trip</option><option value="2">Weekend (≤2 days)</option><option value="3">Up to 3 days</option><option value="5">Up to 5 days</option>
                </select>
              </label>
              <label className="field"><span className="field-label">Travel style</span>
                <select className="select input" value={f.travelStyle} onChange={(e) => set('travelStyle', e.target.value)}>
                  <option value="">Any style</option>{TRAVEL_STYLES.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
                </select>
              </label>
              <label className="field"><span className="field-label">Sort by</span>
                <select className="select input" value={f.sort} onChange={(e) => set('sort', e.target.value)}>
                  <option value="popularity">Popularity</option><option value="budget-asc">Budget: low to high</option><option value="budget-desc">Budget: high to low</option><option value="name">Name</option>
                </select>
              </label>
              <div className="field" style={{ justifyContent: 'flex-end' }}>
                <button className="btn btn-ghost" onClick={() => { setQ(''); setParams({}, { replace: true }); }}><X size={15} /> Clear all</button>
              </div>
            </div>
          )}
        </div>
      </section>

      <section className="container">
        {error ? <ErrorState error={error} onRetry={reload} /> : loading && !data ? <CardSkeletons count={8} /> : data.content.length === 0 ? (
          <EmptyState title="No places match these filters">Try another month, a wider budget or clear a filter.</EmptyState>
        ) : view === 'map' ? (
          <div className="stack">
            <MapView height={560} points={(points || []).filter((p) => visibleIds.has(p.id))} />
            <p className="xs faint">Showing {Math.min(60, data.totalElements)} of {data.totalElements} places. Marker positions are approximate; use “Directions” for navigation.</p>
          </div>
        ) : (
          <>
            <div className="between mb-2"><span className="small muted">{data.totalElements} place{data.totalElements === 1 ? '' : 's'}</span></div>
            <div className="postcard-grid">
              {data.content.map((d) => <DestinationCard key={d.id} d={d} favourite={fav.ids.has(d.id)} onToggleFavourite={fav.toggle} />)}
            </div>
            <Pagination page={data.page} totalPages={data.totalPages} onChange={(p) => { set('page', String(p)); window.scrollTo({ top: 0, behavior: 'smooth' }); }} />
          </>
        )}
      </section>
    </div>
  );
}
