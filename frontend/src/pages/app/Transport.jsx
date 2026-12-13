import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { ArrowRightLeft, ExternalLink, Plus, TrainFront, Plane, Bus, Car, Route } from 'lucide-react';
import { transportApi } from '../../api';
import { useAuth } from '../../context/AuthContext';
import { Alert, Loading, PageHeader } from '../../components/ui/primitives';
import BookingFormModal from '../../components/booking/BookingFormModal';
import { titleCase } from '../../utils/format';

const ICON = { TRAIN: TrainFront, FLIGHT: Plane, BUS: Bus, LOCAL: Car, RENTAL: Car };

/** Transport planner: pre-filled search links and provider directory. No live schedules or fares. */
export default function Transport() {
  const { user } = useAuth();
  const [params] = useSearchParams();
  const [from, setFrom] = useState(params.get('from') || user?.preferences?.homeCity || '');
  const [to, setTo] = useState(params.get('to') || '');
  const [plan, setPlan] = useState(null);
  const [providers, setProviders] = useState(null);
  const [loading, setLoading] = useState(false);
  const [recording, setRecording] = useState(null);

  useEffect(() => { transportApi.providers().then(setProviders).catch(() => setProviders([])); }, []);
  const search = async (e) => {
    e?.preventDefault();
    if (!from.trim() || !to.trim()) return;
    setLoading(true);
    try { setPlan(await transportApi.plan({ from, to })); } catch { setPlan(null); } finally { setLoading(false); }
  };
  useEffect(() => { if (from && to) search(); }, []); // eslint-disable-line

  return (
    <div className="container">
      <PageHeader eyebrow="Transport" title="Plan how to get there"
        subtitle="TravelMate prepares the searches; you check schedules, seats and fares on the provider's site and record what you book." />
      <form className="route-form" onSubmit={search}>
        <label className="field grow"><span className="field-label">From</span><input className="input" value={from} onChange={(e) => setFrom(e.target.value)} placeholder="e.g. Hyderabad" /></label>
        <button type="button" className="icon-btn swap" onClick={() => { setFrom(to); setTo(from); }} aria-label="Swap"><ArrowRightLeft size={16} /></button>
        <label className="field grow"><span className="field-label">To</span><input className="input" value={to} onChange={(e) => setTo(e.target.value)} placeholder="e.g. Warangal" /></label>
        <button className="btn btn-primary" type="submit" style={{ alignSelf: 'flex-end' }}><Route size={16} /> Plan route</button>
      </form>
      {loading && <Loading label="Preparing search links…" />}
      {plan && !loading && (
        <section className="section-tight">
          <Alert tone="info" className="mb-2">{plan.notice}</Alert>
          <div className="link-grid">
            {plan.links.map((l) => {
              const Icon = ICON[l.transportType] || Route;
              return (
                <a key={l.label} className="link-tile" href={l.url} target="_blank" rel="noreferrer">
                  <Icon size={22} />
                  <strong>{l.label}</strong>
                  <span className="xs faint">{l.note}</span>
                  <ExternalLink size={14} className="link-tile-go" />
                </a>
              );
            })}
          </div>
          <div className="row-wrap mt-2">
            <button className="btn btn-gold" onClick={() => setRecording({ bookingType: 'TRAIN', fromLocation: plan.from, toLocation: plan.to, title: `${plan.from} → ${plan.to}` })}><Plus size={16} /> I booked something - record it</button>
          </div>
        </section>
      )}
      <section className="section-tight">
        <h2>Provider directory</h2>
        {!providers ? <Loading /> : (
          <div className="grid grid-3">
            {providers.map((p) => {
              const Icon = ICON[p.transportType] || Route;
              return (
                <div key={p.id} className="card provider">
                  <div className="row"><span className="icon-circle"><Icon size={18} /></span><div className="grow"><strong>{p.name}</strong><div className="xs faint">{titleCase(p.transportType)} · {p.coverage}</div></div></div>
                  <p className="small muted mt-1">{p.notes}</p>
                  {p.website && <a className="btn btn-sm" href={p.website} target="_blank" rel="noreferrer"><ExternalLink size={14} /> Open {p.website.replace(/^https?:\/\/(www\.)?/, '').replace(/\/.*$/, '')}</a>}
                </div>
              );
            })}
          </div>
        )}
      </section>
      <BookingFormModal open={!!recording} preset={recording || undefined} onClose={() => setRecording(null)} />
    </div>
  );
}
