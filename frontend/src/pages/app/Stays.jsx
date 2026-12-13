import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Plus, Search } from 'lucide-react';
import { destinationApi, hotelApi, stateApi } from '../../api';
import { useAsync, useDebounce } from '../../hooks/useAsync';
import { useToast } from '../../context/ToastContext';
import { Alert, CardSkeletons, EmptyState, ErrorState, PageHeader, Pagination } from '../../components/ui/primitives';
import { Modal } from '../../components/ui/Modal';
import { Input, Select, Textarea } from '../../components/ui/Form';
import { HotelCard } from '../../components/trips/Cards';
import BookingFormModal from '../../components/booking/BookingFormModal';
import { PRICE_TIERS, PROPERTY_TYPES } from '../../utils/constants';
import { titleCase } from '../../utils/format';
import { mapsSearch } from '../../utils/maps';

/** Explore stays (no reservations). Save one to a trip as a PLANNED booking record. */
export default function Stays() {
  const toast = useToast();
  const [params, setParams] = useSearchParams();
  const [q, setQ] = useState('');
  const dq = useDebounce(q);
  const [page, setPage] = useState(0);
  const [states, setStates] = useState([]);
  const [destinations, setDestinations] = useState([]);
  const [saving, setSaving] = useState(null);
  const [adding, setAdding] = useState(false);
  const [newStay, setNewStay] = useState(null);
  const filters = { destinationId: params.get('destinationId') || '', state: params.get('state') || '', type: params.get('type') || '', tier: params.get('tier') || '' };
  const set = (k, v) => { const n = new URLSearchParams(params); v ? n.set(k, v) : n.delete(k); setParams(n, { replace: true }); setPage(0); };

  useEffect(() => { stateApi.list().then(setStates).catch(() => {}); destinationApi.all().then(setDestinations).catch(() => {}); }, []);
  useEffect(() => { if (params.get('destinationId') && params.get('add') === '1') setAdding(true); }, []); // eslint-disable-line
  const { data, loading, error, reload } = useAsync(() => hotelApi.search({ q: dq, ...filters, page, size: 12 }), [dq, params.toString(), page]);
  const dest = destinations.find((d) => String(d.id) === filters.destinationId);

  const addStay = async () => {
    try {
      const h = await hotelApi.create({ ...newStay, destinationId: Number(newStay.destinationId), latitude: null, longitude: null, amenities: (newStay.amenities || '').split(',').map((s) => s.trim()).filter(Boolean) });
      toast.success(`${h.name} added - now save it to a trip`);
      setAdding(false); setNewStay(null); reload();
    } catch (e) { toast.error(e.fieldErrors ? Object.values(e.fieldErrors).join(' ') : e); }
  };

  return (
    <div className="container">
      <PageHeader eyebrow="Stays" title={dest ? `Where to stay in ${dest.name}` : 'Hotels, resorts, hostels & homestays'}
        subtitle="A planning list, not a booking engine: check live rates with the property or a booking site, then save the stay to your trip."
        actions={<button className="btn" onClick={() => { setNewStay({ destinationId: filters.destinationId, name: '', propertyType: 'HOMESTAY', priceTier: 'MID_RANGE', area: '', website: '', description: '', amenities: '' }); setAdding(true); }}><Plus size={16} /> Add a stay you found</button>} />
      <div className="filter-bar">
        <div className="input-icon grow"><Search /><input className="input" value={q} onChange={(e) => { setQ(e.target.value); setPage(0); }} placeholder="Search by name or area" aria-label="Search stays" /></div>
        <select className="input select" value={filters.state} onChange={(e) => set('state', e.target.value)} aria-label="State"><option value="">All states</option>{states.map((s) => <option key={s.id} value={s.slug}>{s.name}</option>)}</select>
        <select className="input select" value={filters.destinationId} onChange={(e) => set('destinationId', e.target.value)} aria-label="Destination"><option value="">All destinations</option>{destinations.filter((d) => !filters.state || states.find((s) => s.slug === filters.state)?.name === d.stateName).map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}</select>
        <select className="input select" value={filters.type} onChange={(e) => set('type', e.target.value)} aria-label="Type"><option value="">Any type</option>{PROPERTY_TYPES.map((t) => <option key={t} value={t}>{titleCase(t)}</option>)}</select>
        <select className="input select" value={filters.tier} onChange={(e) => set('tier', e.target.value)} aria-label="Price tier"><option value="">Any price tier</option>{PRICE_TIERS.map((t) => <option key={t} value={t}>{titleCase(t)}</option>)}</select>
      </div>
      {dest && (
        <Alert tone="info" className="mb-2">
          Looking for more options in {dest.name}? <a href={mapsSearch(`hotels in ${dest.name}, ${dest.stateName}, India`)} target="_blank" rel="noreferrer">Browse hotels on Google Maps</a> or{' '}
          <a href={mapsSearch(`homestays in ${dest.name}, ${dest.stateName}, India`)} target="_blank" rel="noreferrer">homestays</a>, then add the one you like.
        </Alert>
      )}
      {error ? <ErrorState error={error} onRetry={reload} /> : loading && !data ? <CardSkeletons count={4} /> : data.content.length === 0 ? (
        <EmptyState title="No stays listed here yet">TravelMate lists a small set of well-known properties. Add a stay you found and save it to your trip.</EmptyState>
      ) : (
        <>
          <div className="grid grid-2">{data.content.map((h) => <HotelCard key={h.id} h={h} onSave={setSaving} />)}</div>
          <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
        </>
      )}
      <p className="xs faint mt-2">Price bands are typical nightly ranges for each tier in India and are not quotes. TravelMate has no access to live availability.</p>

      <BookingFormModal open={!!saving} onClose={() => setSaving(null)}
        preset={saving ? { bookingType: 'HOTEL', status: 'PLANNED', hotelId: saving.id, title: `Stay at ${saving.name}`, providerName: saving.name, providerUrl: saving.website || '', fromLocation: saving.area || '', toLocation: saving.destinationName } : undefined} />

      <Modal open={adding && !!newStay} onClose={() => setAdding(false)} title="Add a stay you found" size="lg"
        footer={<><button className="btn" onClick={() => setAdding(false)}>Cancel</button><button className="btn btn-primary" onClick={addStay} disabled={!newStay?.name || !newStay?.destinationId}>Add stay</button></>}>
        {newStay && (
          <div className="form-grid">
            <Select label="Destination" value={newStay.destinationId} onChange={(e) => setNewStay({ ...newStay, destinationId: e.target.value })} options={[{ value: '', label: 'Choose…' }, ...destinations.map((d) => ({ value: d.id, label: `${d.name} - ${d.stateName}` }))]} />
            <Input label="Name" value={newStay.name} onChange={(e) => setNewStay({ ...newStay, name: e.target.value })} />
            <Select label="Type" value={newStay.propertyType} onChange={(e) => setNewStay({ ...newStay, propertyType: e.target.value })} options={PROPERTY_TYPES.map((t) => ({ value: t, label: titleCase(t) }))} />
            <Select label="Price tier" value={newStay.priceTier} onChange={(e) => setNewStay({ ...newStay, priceTier: e.target.value })} options={PRICE_TIERS.map((t) => ({ value: t, label: titleCase(t) }))} />
            <Input label="Area" value={newStay.area} onChange={(e) => setNewStay({ ...newStay, area: e.target.value })} />
            <Input label="Website" value={newStay.website} onChange={(e) => setNewStay({ ...newStay, website: e.target.value })} placeholder="https://…" />
            <Input className="span-2" label="Amenities (comma separated)" value={newStay.amenities} onChange={(e) => setNewStay({ ...newStay, amenities: e.target.value })} />
            <Textarea className="span-2" label="Notes" value={newStay.description} onChange={(e) => setNewStay({ ...newStay, description: e.target.value })} rows={2} />
          </div>
        )}
      </Modal>
    </div>
  );
}
