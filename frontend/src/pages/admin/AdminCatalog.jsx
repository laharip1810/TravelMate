import { useEffect, useState } from 'react';
import { Pencil, Plus, Search, Trash2 } from 'lucide-react';
import { useParams } from 'react-router-dom';
import { activityApi, adminApi, destinationApi, hotelApi, stateApi, transportApi } from '../../api';
import { useAsync, useDebounce } from '../../hooks/useAsync';
import { useToast } from '../../context/ToastContext';
import { Button, ErrorState, Loading, Pagination, Badge, EmptyState } from '../../components/ui/primitives';
import { ConfirmDialog, Modal } from '../../components/ui/Modal';
import { Checkbox, Input, Select, Textarea } from '../../components/ui/Form';
import { ACTIVITY_CATEGORIES, CURRENCIES, DESTINATION_CATEGORIES, PRICE_TIERS, PROPERTY_TYPES, TRANSPORT_TYPES } from '../../utils/constants';
import { money, titleCase } from '../../utils/format';

const list = (v) => (Array.isArray(v) ? v.join(', ') : v || '');
const toList = (v) => (v || '').split(',').map((s) => s.trim()).filter(Boolean);
const wrap = (arr) => ({ content: arr, page: 0, totalPages: 1, totalElements: arr.length });

/** Field schema per resource: drives table columns, the form and request mapping. */
const RESOURCES = {
  states: {
    title: 'States & UTs', singular: 'state / UT', editOnly: true,
    search: (p) => stateApi.list().then((rows) => wrap(rows.filter((st) => !p.q || st.name.toLowerCase().includes(p.q.toLowerCase())))),
    columns: [['Name', (st) => <><strong>{st.name}</strong><div className="xs muted">{st.code} · {st.capital}</div></>],
      ['Type', (st) => (st.regionType === 'STATE' ? 'State' : 'Union territory')], ['Zone', (st) => st.zone], ['Places', (st) => st.destinationCount],
      ['Official tourism site', (st) => (st.officialTourismWebsite ? <a href={st.officialTourismWebsite} target="_blank" rel="noreferrer">{st.officialTourismWebsite.replace(/^https?:\/\//, '')}</a> : <span className="faint">not listed</span>)]],
    fields: [
      ['capital', 'Capital'], ['zone', 'Zone (e.g. South, North East)'], ['latitude', 'Latitude', 'number'], ['longitude', 'Longitude', 'number'],
      ['officialTourismWebsite', 'Official tourism website (verified only)', 'text', { full: true }], ['wikipediaTitle', 'Wikipedia title (for photo)'],
      ['heroImageUrl', 'Hero image URL (optional)'], ['description', 'Description', 'textarea'],
    ],
    defaults: {},
  },
  destinations: {
    title: 'Destinations', singular: 'destination',
    search: (p) => destinationApi.search({ ...p, sort: 'name' }),
    load: async (row) => {
      const d = await destinationApi.get(row.slug);
      return { ...d.destination, travelTips: d.travelTips, openingHours: d.openingHours, entryFee: d.entryFee, officialWebsite: d.officialWebsite, sourceName: d.sourceName, sourceUrl: d.sourceUrl };
    },
    columns: [['Name', (d) => <><strong>{d.name}</strong><div className="xs muted">{d.district ? `${d.district}, ` : ''}{d.stateName}</div></>], ['Category', (d) => d.category],
      ['Budget/day (est.)', (d) => money(d.estimatedDailyBudget, d.currency)], ['Season', (d) => d.bestSeason], ['Popularity', (d) => d.popularity], ['Featured', (d) => (d.featured ? <Badge tone="gold">Featured</Badge> : '')]],
    fields: [
      ['name', 'Name', 'text', { required: true }], ['stateId', 'State / UT', 'state', { required: true }], ['district', 'District'], ['nearestTown', 'Nearest town'],
      ['category', 'Category', 'select', { options: DESTINATION_CATEGORIES, raw: true }], ['wikipediaTitle', 'Wikipedia title (for photo)'],
      ['latitude', 'Latitude', 'number'], ['longitude', 'Longitude', 'number'], ['estimatedDailyBudget', 'Estimated daily budget (INR)', 'number'],
      ['bestSeason', 'Best season (e.g. Oct–Mar)'], ['recommendedDurationDays', 'Recommended days', 'number'], ['popularity', 'Popularity (0-100)', 'number'],
      ['tags', 'Tags (comma separated)', 'list', { full: true }], ['mainImageUrl', 'Main image URL (optional)', 'text', { full: true }], ['imageCredit', 'Image credit'],
      ['officialWebsite', 'Official website (verified only)'], ['openingHours', 'Opening hours (verified only)'], ['entryFee', 'Entry fee (verified only)'],
      ['sourceName', 'Source name'], ['sourceUrl', 'Source URL'], ['description', 'Description', 'textarea'], ['travelTips', 'Travel tips', 'textarea'],
      ['featured', 'Featured', 'checkbox'], ['coordinatesApproximate', 'Coordinates are approximate', 'checkbox'],
    ],
    defaults: { category: 'Heritage', popularity: 50, recommendedDurationDays: 2, featured: false, coordinatesApproximate: true },
  },
  attractions: {
    title: 'Attractions', singular: 'attraction', needsDestination: true,
    search: (p) => (p.destinationId ? destinationApi.attractions(p.destinationId).then((rows) => wrap(rows.filter((a) => !p.q || a.name.toLowerCase().includes(p.q.toLowerCase())))) : Promise.resolve(wrap([]))),
    columns: [['Name', (a) => <strong>{a.name}</strong>], ['Category', (a) => titleCase(a.category)], ['Coordinates', (a) => (a.latitude ? `${a.latitude}, ${a.longitude}` : <span className="faint">by name</span>)],
      ['Hours / fee', (a) => [a.openingHours, a.entryFee].filter(Boolean).join(' · ') || <span className="faint">not listed</span>]],
    fields: [
      ['destinationId', 'Destination', 'destination', { required: true }], ['name', 'Name', 'text', { required: true }], ['category', 'Category', 'select', { options: ACTIVITY_CATEGORIES }],
      ['latitude', 'Latitude', 'number'], ['longitude', 'Longitude', 'number'], ['openingHours', 'Opening hours (verified only)'], ['entryFee', 'Entry fee (verified only)'],
      ['officialWebsite', 'Official website'], ['sourceName', 'Source'], ['description', 'Description', 'textarea'],
    ],
    defaults: { category: 'SIGHTSEEING' },
  },
  activities: {
    title: 'Activities', singular: 'activity',
    search: (p) => activityApi.search(p),
    columns: [['Name', (a) => <><strong>{a.name}</strong><div className="xs muted">{a.destinationName}</div></>], ['Category', (a) => titleCase(a.category)],
      ['Cost (est.)', (a) => (a.estimatedCost != null ? money(a.estimatedCost, a.currency) : <span className="faint">check locally</span>)], ['Duration', (a) => `${a.durationHours} h`]],
    fields: [
      ['destinationId', 'Destination', 'destination', { required: true }], ['name', 'Name', 'text', { required: true }],
      ['category', 'Category', 'select', { options: ACTIVITY_CATEGORIES }], ['durationHours', 'Duration (hours)', 'number'],
      ['estimatedCost', 'Estimated cost (optional)', 'number'], ['currency', 'Currency', 'select', { options: CURRENCIES }], ['bestTime', 'Best time'],
      ['tags', 'Tags', 'list'], ['description', 'Description', 'textarea'],
    ],
    defaults: { category: 'SIGHTSEEING', currency: 'INR', durationHours: 2 },
  },
  hotels: {
    title: 'Stays', singular: 'stay',
    search: (p) => hotelApi.search(p),
    columns: [['Name', (h) => <><strong>{h.name}</strong><div className="xs muted">{h.destinationName}, {h.stateName}</div></>], ['Type', (h) => titleCase(h.propertyType)],
      ['Tier', (h) => titleCase(h.priceTier)], ['Source', (h) => (h.userContributed ? <Badge tone="teal">Traveller</Badge> : <Badge>Curated</Badge>)]],
    fields: [
      ['destinationId', 'Destination', 'destination', { required: true }], ['name', 'Name', 'text', { required: true }], ['propertyType', 'Type', 'select', { options: PROPERTY_TYPES }],
      ['priceTier', 'Price tier', 'select', { options: PRICE_TIERS }], ['area', 'Area'], ['address', 'Address'], ['latitude', 'Latitude', 'number'], ['longitude', 'Longitude', 'number'],
      ['estPriceMin', 'Indicative min / night', 'number'], ['estPriceMax', 'Indicative max / night', 'number'], ['website', 'Website', 'text', { full: true }],
      ['amenities', 'Amenities (comma separated)', 'list', { full: true }], ['description', 'Description', 'textarea'],
    ],
    defaults: { propertyType: 'HOTEL', priceTier: 'MID_RANGE' },
  },
  transport: {
    title: 'Transport providers', singular: 'provider',
    search: (p) => transportApi.providers().then((rows) => wrap(rows.filter((t) => !p.q || t.name.toLowerCase().includes(p.q.toLowerCase())))),
    columns: [['Provider', (t) => <><strong>{t.name}</strong><div className="xs muted">{t.coverage}</div></>], ['Type', (t) => titleCase(t.transportType)],
      ['Website', (t) => (t.website ? <a href={t.website} target="_blank" rel="noreferrer">{t.website.replace(/^https?:\/\//, '')}</a> : '')]],
    fields: [
      ['name', 'Name', 'text', { required: true }], ['transportType', 'Type', 'select', { options: TRANSPORT_TYPES }], ['coverage', 'Coverage'],
      ['website', 'Website (official domain)', 'text', { full: true }], ['notes', 'Notes', 'textarea'], ['active', 'Active', 'checkbox'],
    ],
    defaults: { transportType: 'TRAIN', active: true },
  },
};

export default function AdminCatalog() {
  const { resource = 'destinations' } = useParams();
  const cfg = RESOURCES[resource] || RESOURCES.destinations;
  const toast = useToast();
  const [q, setQ] = useState('');
  const dq = useDebounce(q);
  const [page, setPage] = useState(0);
  const [destinations, setDestinations] = useState([]);
  const [states, setStates] = useState([]);
  const [destFilter, setDestFilter] = useState('');
  const [editing, setEditing] = useState(null);
  const [saving, setSaving] = useState(false);
  const [deleting, setDeleting] = useState(null);
  const { data, loading, error, reload } = useAsync(() => cfg.search({ q: dq, page, size: 15, destinationId: destFilter || undefined }), [resource, dq, page, destFilter]);

  useEffect(() => { setPage(0); setQ(''); }, [resource]);
  useEffect(() => {
    destinationApi.all().then(setDestinations).catch(() => {});
    stateApi.list().then(setStates).catch(() => {});
  }, []);

  const open = async (item) => {
    if (!item) { setEditing({ ...cfg.defaults, destinationId: cfg.needsDestination ? destFilter : undefined }); return; }
    try {
      const full = cfg.load ? await cfg.load(item) : item;
      const form = { ...full };
      cfg.fields.forEach(([k, , type]) => { if (type === 'list') form[k] = list(full[k]); });
      setEditing(form);
    } catch (e) { toast.error(e); }
  };

  const save = async () => {
    setSaving(true);
    const body = {};
    cfg.fields.forEach(([k, , type]) => {
      let v = editing[k];
      if (type === 'list') v = toList(v);
      if (type === 'number' || type === 'destination' || type === 'state') v = v === '' || v === undefined || v === null ? null : Number(v);
      if (type === 'checkbox') v = !!v;
      body[k] = v === '' ? null : v;
    });
    try {
      editing.id ? await adminApi.update(resource, editing.id, body) : await adminApi.create(resource, body);
      toast.success(`${titleCase(cfg.singular)} saved`);
      setEditing(null);
      reload();
    } catch (e) {
      toast.error(e.fieldErrors ? `${e.message}: ${Object.entries(e.fieldErrors).map(([k, v]) => `${k} ${v}`).join(', ')}` : e);
    } finally { setSaving(false); }
  };

  const remove = async () => {
    try { await adminApi.remove(resource, deleting.id); toast.success('Deleted'); setDeleting(null); reload(); } catch (e) { toast.error(e); }
  };

  return (
    <div>
      <div className="between mb-2">
        <div className="row-wrap grow">
          <div className="input-icon" style={{ maxWidth: 360, flex: 1 }}><Search size={16} /><input className="input" placeholder={`Search ${cfg.title.toLowerCase()}`} value={q} onChange={(e) => { setQ(e.target.value); setPage(0); }} aria-label="Search" /></div>
          {cfg.needsDestination && (
            <select className="input select" style={{ maxWidth: 300 }} value={destFilter} onChange={(e) => setDestFilter(e.target.value)} aria-label="Destination">
              <option value="">Choose a destination…</option>
              {destinations.map((d) => <option key={d.id} value={d.id}>{d.name} ({d.stateName})</option>)}
            </select>
          )}
        </div>
        {!cfg.editOnly && <Button variant="primary" icon={Plus} onClick={() => open(null)}>Add {cfg.singular}</Button>}
      </div>
      {cfg.needsDestination && !destFilter ? <EmptyState title="Pick a destination">Attractions are managed per destination.</EmptyState>
        : error ? <ErrorState error={error} onRetry={reload} /> : loading && !data ? <Loading /> : (
        <>
          <div className="table-wrap"><table className="table">
            <thead><tr>{cfg.columns.map(([h]) => <th key={h}>{h}</th>)}<th /></tr></thead>
            <tbody>{data.content.map((row) => (
              <tr key={row.id}>{cfg.columns.map(([h, render]) => <td key={h}>{render(row)}</td>)}
                <td className="nowrap"><button className="btn btn-ghost btn-sm" onClick={() => open(row)} aria-label="Edit"><Pencil size={14} /></button>
                  {!cfg.editOnly && <button className="btn btn-ghost btn-sm" onClick={() => setDeleting(row)} aria-label="Delete"><Trash2 size={14} /></button>}</td></tr>
            ))}</tbody>
          </table></div>
          {cfg.editOnly && <p className="xs muted mt-2">India's 28 states and 8 union territories are fixed; you can edit their descriptive details.</p>}
          <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
        </>
      )}

      <Modal open={!!editing} onClose={() => setEditing(null)} title={`${editing?.id ? 'Edit' : 'Add'} ${cfg.singular}`} size="lg"
        footer={<><Button onClick={() => setEditing(null)}>Cancel</Button><Button variant="primary" loading={saving} onClick={save}>Save</Button></>}>
        {editing && (
          <div className="form-grid">
            {cfg.fields.map(([k, label, type = 'text', opts = {}]) => {
              const common = { label, value: editing[k] ?? '', onChange: (e) => setEditing({ ...editing, [k]: e.target.value }) };
              if (type === 'select') return <Select key={k} {...common} options={opts.options.map((o) => ({ value: o, label: opts.raw ? o : titleCase(o) }))} />;
              if (type === 'destination') return <Select key={k} {...common} placeholder="Choose destination" options={destinations.map((d) => ({ value: d.id, label: `${d.name}, ${d.stateName}` }))} />;
              if (type === 'state') return <Select key={k} {...common} placeholder="Choose state / UT" options={states.map((st) => ({ value: st.id, label: st.name }))} />;
              if (type === 'textarea') return <Textarea key={k} {...common} className="full" rows={3} />;
              if (type === 'checkbox') return <Checkbox key={k} label={label} checked={!!editing[k]} onChange={(e) => setEditing({ ...editing, [k]: e.target.checked })} />;
              return <Input key={k} {...common} type={type === 'list' ? 'text' : type} step={type === 'number' ? 'any' : undefined} required={opts.required} className={opts.full ? 'full' : ''} />;
            })}
          </div>
        )}
      </Modal>
      <ConfirmDialog open={!!deleting} danger title={`Delete ${cfg.singular}?`} confirmLabel="Delete"
        message={resource === 'hotels' ? 'The stay is hidden from search but kept for existing booking records.' : 'This cannot be undone. Related records may also be removed.'}
        onClose={() => setDeleting(null)} onConfirm={remove} />
    </div>
  );
}
