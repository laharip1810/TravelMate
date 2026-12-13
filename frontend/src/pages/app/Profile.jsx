import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { Camera, Globe2, MapPin, Save, Trophy } from 'lucide-react';
import { stateApi, userApi } from '../../api';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { Avatar, Badge, Button, PageHeader, StatCard, StatusBadge } from '../../components/ui/primitives';
import { ChipSelect, Input, Select, Textarea } from '../../components/ui/Form';
import { CURRENCIES, INTERESTS, TRAVEL_STYLES } from '../../utils/constants';
import { dateRange, titleCase } from '../../utils/format';

export default function Profile() {
  const { user, setUser } = useAuth();
  const toast = useToast();
  const fileRef = useRef(null);
  const [form, setForm] = useState(null);
  const [history, setHistory] = useState(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!user) return;
    setForm({ fullName: user.fullName, phone: user.phone || '', bio: user.bio || '', travelStyle: user.preferences?.travelStyle || 'BALANCED',
      preferredCurrency: user.preferences?.preferredCurrency || 'INR', interests: user.preferences?.interests || [], homeCity: user.preferences?.homeCity || '',
      homeState: user.homeState || '' });
  }, [user]);
  useEffect(() => { userApi.history().then(setHistory).catch(() => {}); stateApi.list().then(setStates).catch(() => {}); }, []);
  const [states, setStates] = useState([]);
  const removePhoto = async () => {
    try { setUser(await userApi.removeAvatar()); toast.success('Profile photo removed'); } catch (err) { toast.error(err); }
  };

  const save = async (e) => {
    e.preventDefault();
    setSaving(true);
    try { setUser(await userApi.update(form)); toast.success('Profile saved'); } catch (err) { toast.error(err); } finally { setSaving(false); }
  };
  const upload = async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (file.size > 2 * 1024 * 1024) { toast.warning('Image must be 2 MB or smaller'); return; }
    try { setUser(await userApi.uploadAvatar(file)); toast.success('Profile picture updated'); } catch (err) { toast.error(err); }
  };

  if (!form) return null;
  return (
    <div className="container">
      <PageHeader eyebrow="Profile" title="Your traveller profile" subtitle="Preferences personalise recommendations, AI answers and currency display." />
      <div className="grid grid-main-side">
        <form className="card stack" onSubmit={save}>
          <div className="row">
            <Avatar name={user.fullName} url={user.avatarUrl} large />
            <div>
              <h3 style={{ marginBottom: 4 }}>{user.fullName}</h3>
              <div className="small muted">{user.email}</div>
              <div className="row mt-2">{user.roles.map((r) => <Badge key={r} tone={r === 'ADMIN' ? 'gold' : 'teal'}>{r}</Badge>)}
                <Button type="button" size="sm" icon={Camera} onClick={() => fileRef.current?.click()}>Change photo</Button>
                {user.avatarUrl && <Button type="button" size="sm" variant="ghost" onClick={removePhoto}>Remove</Button>}
                <input ref={fileRef} type="file" accept="image/png,image/jpeg,image/webp,image/gif" hidden onChange={upload} /></div>
            </div>
          </div>
          <div className="form-grid">
            <Input label="Full name" value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} required />
            <Input label="Phone" value={form.phone} onChange={(e) => setForm({ ...form, phone: e.target.value })} />
            <Input label="Home city" value={form.homeCity} onChange={(e) => setForm({ ...form, homeCity: e.target.value })} />
            <Select label="Home state / UT" value={form.homeState} onChange={(e) => setForm({ ...form, homeState: e.target.value })} options={[{ value: '', label: 'Not set' }, ...states.map((st) => ({ value: st.name, label: st.name }))]} />
            <Select label="Preferred currency" value={form.preferredCurrency} onChange={(e) => setForm({ ...form, preferredCurrency: e.target.value })} options={CURRENCIES} />
            <Select label="Preferred travel style" value={form.travelStyle} onChange={(e) => setForm({ ...form, travelStyle: e.target.value })} options={TRAVEL_STYLES} />
            <Textarea className="full" label="Bio" rows={3} maxLength={500} value={form.bio} onChange={(e) => setForm({ ...form, bio: e.target.value })} />
            <div className="field full"><span className="label">Travel interests</span><ChipSelect options={INTERESTS} value={form.interests} onChange={(interests) => setForm({ ...form, interests })} format={titleCase} /></div>
          </div>
          <div><Button type="submit" variant="primary" icon={Save} loading={saving}>Save profile</Button></div>
        </form>
        <div className="stack">
          <StatCard icon={Trophy} label="Completed trips" value={history?.completedTrips ?? '—'} />
          <StatCard icon={Globe2} tone="navy" label="States & UTs visited" value={history?.statesVisited ?? '—'} />
          <StatCard icon={MapPin} tone="gold" label="Destinations visited" value={history?.destinationsVisited ?? '—'} />
          <div className="card">
            <h4>Travel history</h4>
            {history?.trips?.length ? history.trips.map((t) => (
              <Link key={t.id} to={`/app/trips/${t.id}`} className="history-line"><div className="grow"><div className="bold small">{t.name}</div><div className="xs muted">{t.destinationName} · {dateRange(t.startDate, t.endDate)}</div></div><StatusBadge status={t.status} /></Link>
            )) : <p className="small muted">Completed trips will appear here.</p>}
          </div>
        </div>
      </div>
    </div>
  );
}
