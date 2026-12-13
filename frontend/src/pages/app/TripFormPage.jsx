import { useEffect, useState } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { Save } from 'lucide-react';
import { destinationApi, tripApi } from '../../api';
import { Alert, Button, Loading, PageHeader } from '../../components/ui/primitives';
import { ChipSelect, Input, Select, Textarea } from '../../components/ui/Form';
import { CURRENCIES, INTERESTS, TRAVEL_STYLES, TRIP_STATUSES } from '../../utils/constants';
import { addDaysIso, money, titleCase, todayIso } from '../../utils/format';
import WikiImage from '../../components/media/WikiImage';
import { useToast } from '../../context/ToastContext';
import { useAuth } from '../../context/AuthContext';

export function validateTrip(f) {
  const e = {};
  if (!f.name?.trim()) e.name = 'Give your trip a name';
  if (!f.destinationId && !f.destinationName?.trim()) e.destinationName = 'Choose or type a destination';
  if (!f.startDate) e.startDate = 'Required';
  if (!f.endDate) e.endDate = 'Required';
  if (f.startDate && f.endDate && f.endDate < f.startDate) e.endDate = 'End date must be on or after the start date';
  if (!(Number(f.travellerCount) >= 1)) e.travellerCount = 'At least 1 traveller';
  if (Number(f.totalBudget) < 0 || f.totalBudget === '') e.totalBudget = 'Enter a budget (0 or more)';
  return e;
}

export default function TripFormPage() {
  const { id } = useParams();
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const toast = useToast();
  const { user } = useAuth();
  const editing = !!id;
  const [destinations, setDestinations] = useState([]);
  const [form, setForm] = useState({
    name: '', destinationId: params.get('destinationId') || '', destinationName: '', startDate: todayIso(14), endDate: todayIso(18),
    travellerCount: 2, totalBudget: 30000, currency: user?.preferences?.preferredCurrency || 'INR', travelStyle: user?.preferences?.travelStyle || 'BALANCED',
    interests: user?.preferences?.interests || [], notes: '', visibility: 'PRIVATE', status: 'PLANNING',
  });
  const [errors, setErrors] = useState({});
  const [loading, setLoading] = useState(editing);
  const [saving, setSaving] = useState(false);
  const [serverError, setServerError] = useState(null);

  const [stateFilter, setStateFilter] = useState('');
  useEffect(() => { destinationApi.all().then(setDestinations).catch(() => {}); }, []);
  useEffect(() => {
    const d = destinations.find((x) => String(x.id) === String(form.destinationId));
    if (d && !stateFilter) setStateFilter(d.stateName);
  }, [destinations, form.destinationId]); // eslint-disable-line
  useEffect(() => {
    if (!editing) return;
    tripApi.get(id).then((t) => {
      setForm({
        name: t.name, destinationId: t.destinationId || '', destinationName: t.destinationId ? '' : t.destinationName,
        startDate: t.startDate, endDate: t.endDate, travellerCount: t.travellerCount, totalBudget: t.totalBudget,
        currency: t.currency, travelStyle: t.travelStyle || 'BALANCED', interests: t.interests || [], notes: t.notes || '',
        visibility: t.visibility, status: t.status,
      });
    }).catch((e) => toast.error(e)).finally(() => setLoading(false));
  }, [editing, id, toast]);

  useEffect(() => {
    if (editing || !form.destinationId || form.name) return;
    const d = destinations.find((x) => String(x.id) === String(form.destinationId));
    if (d) setForm((f) => ({ ...f, name: `${d.name} getaway`, currency: f.currency, endDate: addDaysIso(f.startDate, (d.recommendedDurationDays || 4) - 1) }));
  }, [destinations, form.destinationId, editing, form.name]);

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    const v = validateTrip(form);
    setErrors(v);
    if (Object.keys(v).length) return;
    setSaving(true);
    setServerError(null);
    const body = { ...form, destinationId: form.destinationId ? Number(form.destinationId) : null, travellerCount: Number(form.travellerCount), totalBudget: String(form.totalBudget) };
    try {
      const saved = editing ? await tripApi.update(id, body) : await tripApi.create(body);
      toast.success(editing ? 'Trip updated' : 'Trip created — now build your itinerary!');
      navigate(`/app/trips/${saved.id}${editing ? '' : '/itinerary'}`);
    } catch (err) {
      setServerError(err.message);
      if (err.fieldErrors) setErrors(err.fieldErrors);
    } finally { setSaving(false); }
  };

  if (loading) return <Loading />;
  const selected = destinations.find((x) => String(x.id) === String(form.destinationId));
  const stateNames = [...new Set(destinations.map((d) => d.stateName))].sort();
  const options = destinations.filter((d) => !stateFilter || d.stateName === stateFilter);

  return (
    <div className="container">
      <PageHeader eyebrow={editing ? 'Edit trip' : 'New trip'} title={editing ? 'Edit trip details' : 'Plan a new trip'} subtitle="Dates, travellers and budget drive your itinerary, recommendations and budget tracking." />
      <form className="grid grid-main-side" onSubmit={submit} noValidate>
        <div className="card stack">
          {serverError && <Alert tone="danger">{serverError}</Alert>}
          <div className="form-grid">
            <Input className="full" label="Trip name" value={form.name} onChange={set('name')} error={errors.name} placeholder="e.g. Goa beach escape" />
            <Select label="State / union territory" value={stateFilter} onChange={(e) => { setStateFilter(e.target.value); setForm({ ...form, destinationId: '' }); }}
              options={[{ value: '', label: 'All of India' }, ...stateNames.map((n) => ({ value: n, label: n }))]} />
            <Select label="Destination" value={form.destinationId} onChange={set('destinationId')} error={errors.destinationName}
              options={[{ value: '', label: 'Other (type below)' }, ...options.map((d) => ({ value: d.id, label: stateFilter ? d.name : `${d.name} - ${d.stateName}` }))]} />
            <Input className="full" label="Or a custom destination" value={form.destinationName} onChange={set('destinationName')} disabled={!!form.destinationId} placeholder="Anywhere - e.g. Singapore or a small village" />
            <Input label="Start date" type="date" value={form.startDate} onChange={set('startDate')} error={errors.startDate} />
            <Input label="End date" type="date" value={form.endDate} min={form.startDate} onChange={set('endDate')} error={errors.endDate} />
            <Input label="Travellers" type="number" min={1} max={50} value={form.travellerCount} onChange={set('travellerCount')} error={errors.travellerCount} />
            <div className="form-grid" style={{ gridTemplateColumns: '2fr 1fr', gap: 8 }}>
              <Input label="Total budget" type="number" min={0} step="0.01" value={form.totalBudget} onChange={set('totalBudget')} error={errors.totalBudget} />
              <Select label="Currency" value={form.currency} onChange={set('currency')} options={CURRENCIES} />
            </div>
            <Select label="Travel style" value={form.travelStyle} onChange={set('travelStyle')} options={TRAVEL_STYLES} />
            <Select label="Visibility" value={form.visibility} onChange={set('visibility')} options={[{ value: 'PRIVATE', label: 'Private (members only)' }, { value: 'GROUP', label: 'Group' }, { value: 'PUBLIC', label: 'Public' }]} />
            {editing && <Select label="Status" value={form.status} onChange={set('status')} options={TRIP_STATUSES.map((s) => ({ value: s, label: titleCase(s) }))} />}
            <div className="field full"><span className="label">Interests</span><ChipSelect options={INTERESTS} value={form.interests} onChange={(interests) => setForm({ ...form, interests })} format={titleCase} /></div>
            <Textarea className="full" label="Notes" value={form.notes} onChange={set('notes')} placeholder="Visa reminders, ideas, must-dos…" />
          </div>
          <div className="row"><Button type="submit" variant="primary" size="lg" icon={Save} loading={saving}>{editing ? 'Save changes' : 'Create trip'}</Button><Button type="button" onClick={() => navigate(-1)}>Cancel</Button></div>
        </div>
        <div className="card card-flush preview-card">
          <WikiImage title={selected?.wikipediaTitle} src={selected?.mainImageUrl} name={selected?.name || 'Your trip'} category={selected?.category} className="preview-img" />
          <div style={{ padding: 20 }}>
            <h3>{selected ? selected.name : 'Your trip'}</h3>
            {selected ? (
              <>
                <div className="xs faint mb-1">{selected.category} · {selected.stateName}</div>
                <p className="small muted">{selected.description}</p>
                <dl className="kv">
                  <dt>Best season</dt><dd>{selected.bestSeason || 'Varies'}</dd>
                  <dt>Ideal stay</dt><dd>{selected.recommendedDurationDays} days</dd>
                  <dt>Daily spend</dt><dd>~{money(selected.estimatedDailyBudget, selected.currency)} / person <span className="estimate">estimate</span></dd>
                  <dt>Rough total</dt><dd>~{money(selected.estimatedDailyBudget * Number(form.travellerCount || 1) * (Math.max(1, (new Date(form.endDate) - new Date(form.startDate)) / 86400000 + 1) || 1), selected.currency)} <span className="estimate">estimate</span></dd>
                </dl>
              </>
            ) : <p className="small muted">Pick a catalogue destination for maps, recommendations and budget hints - or type any place.</p>}
          </div>
        </div>
      </form>
    </div>
  );
}
