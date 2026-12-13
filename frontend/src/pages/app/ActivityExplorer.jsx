import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Search, Sparkles, Wand2 } from 'lucide-react';
import { activityApi, destinationApi, favouriteApi, tripApi } from '../../api';
import { useAsync, useDebounce } from '../../hooks/useAsync';
import { ActivityCard } from '../../components/trips/Cards';
import { Alert, Button, CardSkeletons, EmptyState, ErrorState, PageHeader, Pagination, Tabs } from '../../components/ui/primitives';
import { ChipSelect, Input, Select } from '../../components/ui/Form';
import AddToItineraryModal from '../../components/trips/AddToItineraryModal';
import { ACTIVITY_CATEGORIES, CURRENCIES, TRAVEL_STYLES } from '../../utils/constants';
import { titleCase } from '../../utils/format';
import { useToast } from '../../context/ToastContext';

export default function ActivityExplorer() {
  const [params] = useSearchParams();
  const toast = useToast();
  const [mode, setMode] = useState(params.get('tripId') ? 'recommend' : 'browse');
  const [destinations, setDestinations] = useState([]);
  const [trips, setTrips] = useState([]);
  const [adding, setAdding] = useState(null);
  const [favs, setFavs] = useState(new Set());
  const [q, setQ] = useState('');
  const dq = useDebounce(q);
  const [f, setF] = useState({ destinationId: params.get('destinationId') || '', category: '', sort: 'name', maxCost: '', page: 0 });
  const [r, setR] = useState({ tripId: params.get('tripId') || '', destinationId: params.get('destinationId') || '', interests: [], travelStyle: '', maxBudget: '', currency: 'INR', availableHours: '' });
  const [recoParams, setRecoParams] = useState(r);

  useEffect(() => {
    destinationApi.all().then(setDestinations).catch(() => {});
    tripApi.list().then(setTrips).catch(() => {});
    favouriteApi.list().then((l) => setFavs(new Set(l.filter((x) => x.targetType === 'ACTIVITY').map((x) => x.targetId)))).catch(() => {});
  }, []);

  const browse = useAsync(() => (mode === 'browse' ? activityApi.search({ q: dq, ...f, size: 12 }) : Promise.resolve(null)), [mode, dq, JSON.stringify(f)]);
  const recos = useAsync(() => (mode === 'recommend' ? activityApi.recommendations({ ...recoParams, limit: 18 }) : Promise.resolve(null)), [mode, JSON.stringify(recoParams)]);

  const toggleFav = async (a) => {
    try {
      if (favs.has(a.id)) { await favouriteApi.remove('ACTIVITY', a.id); favs.delete(a.id); } else { await favouriteApi.add('ACTIVITY', a.id); favs.add(a.id); }
      setFavs(new Set(favs));
    } catch (e) { toast.error(e); }
  };
  const destOptions = [{ value: '', label: 'All destinations' }, ...destinations.map((d) => ({ value: d.id, label: `${d.name} - ${d.stateName}` }))];

  return (
    <div className="container">
      <PageHeader eyebrow="Activity explorer" title="Things to do across India" subtitle="Attractions and signature experiences - or personalised recommendations that explain themselves." />
      <Tabs value={mode} onChange={setMode} tabs={[{ value: 'browse', label: 'Browse', icon: Search }, { value: 'recommend', label: 'Recommended for you', icon: Wand2 }]} />

      {mode === 'browse' && (
        <>
          <div className="card mt-2 mb-2">
            <div className="grid grid-4" style={{ alignItems: 'end' }}>
              <div className="field"><label htmlFor="aq">Search</label><div className="input-icon"><Search size={16} /><input id="aq" className="input" placeholder="Name or tag" value={q} onChange={(e) => setQ(e.target.value)} /></div></div>
              <Select label="Destination" value={f.destinationId} onChange={(e) => setF({ ...f, destinationId: e.target.value, page: 0 })} options={destOptions} />
              <Input label="Max estimated cost (₹)" type="number" min="0" value={f.maxCost} onChange={(e) => setF({ ...f, maxCost: e.target.value, page: 0 })} hint="Activities with unknown cost are kept" />
              <Select label="Sort" value={f.sort} onChange={(e) => setF({ ...f, sort: e.target.value })} options={[{ value: 'name', label: 'Name' }, { value: 'cost', label: 'Estimated cost' }, { value: 'duration', label: 'Duration' }]} />
            </div>
            <div className="row-wrap mt-2">
              <button className={`chip ${!f.category ? 'active' : ''}`} onClick={() => setF({ ...f, category: '', page: 0 })}>All</button>
              {ACTIVITY_CATEGORIES.map((c) => <button key={c} className={`chip ${f.category === c ? 'active' : ''}`} onClick={() => setF({ ...f, category: c, page: 0 })}>{titleCase(c)}</button>)}
            </div>
          </div>
          {browse.error ? <ErrorState error={browse.error} onRetry={browse.reload} /> : !browse.data ? <CardSkeletons /> : browse.data.content.length ? (
            <>
              <div className="grid grid-2">{browse.data.content.map((a) => <ActivityCard key={a.id} a={a} onAdd={setAdding} onFavourite={toggleFav} favourite={favs.has(a.id)} />)}</div>
              <Pagination page={browse.data.page} totalPages={browse.data.totalPages} onChange={(p) => setF({ ...f, page: p })} />
            </>
          ) : <EmptyState icon={Sparkles} title="No activities found" />}
        </>
      )}

      {mode === 'recommend' && (
        <>
          <form className="card mt-2 mb-2 stack" onSubmit={(e) => { e.preventDefault(); setRecoParams(r); }}>
            <div className="grid grid-4" style={{ alignItems: 'end' }}>
              <Select label="For trip" value={r.tripId} onChange={(e) => setR({ ...r, tripId: e.target.value })} options={[{ value: '', label: 'No trip (use filters)' }, ...trips.map((t) => ({ value: t.id, label: t.name }))]} />
              <Select label="Destination" value={r.destinationId} onChange={(e) => setR({ ...r, destinationId: e.target.value })} options={destOptions} />
              <Select label="Travel style" value={r.travelStyle} onChange={(e) => setR({ ...r, travelStyle: e.target.value })} options={[{ value: '', label: 'From my profile' }, ...TRAVEL_STYLES]} />
              <Input label="Available time (hours)" type="number" min="0.5" step="0.5" value={r.availableHours} onChange={(e) => setR({ ...r, availableHours: e.target.value })} />
              <Input label="Max per activity" type="number" min="0" value={r.maxBudget} onChange={(e) => setR({ ...r, maxBudget: e.target.value })} />
              <Select label="Budget currency" value={r.currency} onChange={(e) => setR({ ...r, currency: e.target.value })} options={CURRENCIES} />
            </div>
            <div className="field"><span className="label">Interests (leave empty to use your profile / trip)</span>
              <ChipSelect options={ACTIVITY_CATEGORIES} value={r.interests} onChange={(interests) => setR({ ...r, interests })} format={titleCase} /></div>
            <div><Button variant="primary" icon={Wand2} type="submit">Get recommendations</Button></div>
          </form>
          <Alert tone="info" className="mb-2">Scores combine your interests, travel style, budget, destination popularity, straight-line distance and available time. Costs are estimates; unknown costs are never treated as free. Each card shows why it was recommended.</Alert>
          {recos.error ? <ErrorState error={recos.error} onRetry={recos.reload} /> : !recos.data ? <CardSkeletons /> : recos.data.length ? (
            <div className="grid grid-2">{recos.data.map((x) => <ActivityCard key={x.activity.id} a={x.activity} score={x.score} reasons={x.reasons} onAdd={setAdding} onFavourite={toggleFav} favourite={favs.has(x.activity.id)} />)}</div>
          ) : <EmptyState icon={Wand2} title="No matches">Try increasing your available time or budget.</EmptyState>}
        </>
      )}

      <AddToItineraryModal activity={adding} tripId={r.tripId && mode === 'recommend' ? r.tripId : undefined} onClose={() => setAdding(null)} />
    </div>
  );
}
