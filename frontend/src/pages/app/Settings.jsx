import { useEffect, useState } from 'react';
import { KeyRound, RefreshCw } from 'lucide-react';
import { miscApi, userApi } from '../../api';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { useConfig } from '../../context/ConfigContext';
import { Alert, Badge, Button, PageHeader } from '../../components/ui/primitives';
import { Checkbox, Input, Select } from '../../components/ui/Form';
import { CURRENCIES } from '../../utils/constants';
import { dateTime, titleCase } from '../../utils/format';

export default function Settings() {
  const { user, setUser } = useAuth();
  const toast = useToast();
  const config = useConfig();
  const [pw, setPw] = useState({ currentPassword: '', newPassword: '', confirm: '' });
  const [saving, setSaving] = useState(false);
  const [rates, setRates] = useState(null);
  const [base, setBase] = useState(user?.preferences?.preferredCurrency || 'INR');
  const [conv, setConv] = useState({ amount: 100, from: 'USD', to: user?.preferences?.preferredCurrency || 'INR', result: null });

  useEffect(() => { miscApi.rates(base).then(setRates).catch(() => {}); }, [base]);

  const changePw = async (e) => {
    e.preventDefault();
    if (pw.newPassword !== pw.confirm) return toast.warning('New passwords do not match');
    setSaving(true);
    try { await userApi.changePassword({ currentPassword: pw.currentPassword, newPassword: pw.newPassword }); toast.success('Password changed'); setPw({ currentPassword: '', newPassword: '', confirm: '' }); }
    catch (err) { toast.error(err); } finally { setSaving(false); }
    return undefined;
  };
  const toggleNotifications = async (enabled) => {
    try {
      setUser(await userApi.update({ fullName: user.fullName, phone: user.phone, bio: user.bio, travelStyle: user.preferences?.travelStyle,
        preferredCurrency: user.preferences?.preferredCurrency, interests: user.preferences?.interests, homeCity: user.preferences?.homeCity, notificationsEnabled: enabled }));
      toast.success('Preference saved');
    } catch (e) { toast.error(e); }
  };
  const convert = async () => {
    try { setConv({ ...conv, result: await miscApi.convert(conv.amount, conv.from, conv.to) }); } catch (e) { toast.error(e); }
  };

  return (
    <div className="container">
      <PageHeader eyebrow="Settings" title="Account & app settings" />
      <div className="grid-2">
        <form className="card stack" onSubmit={changePw}>
          <h3><KeyRound size={20} style={{ verticalAlign: -3 }} /> Change password</h3>
          <Input label="Current password" type="password" autoComplete="current-password" value={pw.currentPassword} onChange={(e) => setPw({ ...pw, currentPassword: e.target.value })} required />
          <Input label="New password" type="password" autoComplete="new-password" hint="At least 8 characters with letters and numbers" value={pw.newPassword} onChange={(e) => setPw({ ...pw, newPassword: e.target.value })} required />
          <Input label="Confirm new password" type="password" autoComplete="new-password" value={pw.confirm} onChange={(e) => setPw({ ...pw, confirm: e.target.value })} required />
          <div><Button type="submit" variant="primary" loading={saving}>Update password</Button></div>
        </form>
        <div className="card stack">
          <h3>Notifications</h3>
          <Checkbox label="Show in-app notifications for invitations, bookings, budget warnings and reminders" checked={user?.preferences?.notificationsEnabled ?? true} onChange={(e) => toggleNotifications(e.target.checked)} />
          <h3 className="mt-4">Integrations status</h3>
          <div className="stack-sm small">
            <div className="between"><span>TravelMate AI (Google Gemini)</span><Badge tone={config.geminiConfigured ? 'success' : 'warning'}>{config.geminiConfigured ? 'Gemini connected' : 'Offline planner'}</Badge></div>
            <div className="between"><span>Maps (OpenStreetMap + Google Maps links)</span><Badge tone="success">Ready - no key needed</Badge></div>
            <div className="between"><span>Exchange rates</span><Badge tone="gold">Admin-managed, not live</Badge></div>
          </div>
          {!config.reachable && <Alert tone="danger">The backend could not be reached.</Alert>}
        </div>
        <div className="card stack">
          <div className="between"><h3>Exchange rates</h3><Select value={base} onChange={(e) => setBase(e.target.value)} options={CURRENCIES} aria-label="Base currency" /></div>
          {rates && (
            <>
              <Alert tone={rates.source === 'MANUAL' ? 'info' : 'warning'}>{rates.notice}</Alert>
              <div className="table-wrap"><table className="table"><tbody>
                {Object.entries(rates.rates).filter(([c]) => c !== base).map(([c, r]) => <tr key={c}><td>1 {base}</td><td className="right bold">{Number(r).toFixed(4)} {c}</td></tr>)}
              </tbody></table></div>
              <span className="xs muted">Source: {titleCase(rates.source)} · {dateTime(rates.fetchedAt)}</span>
            </>
          )}
        </div>
        <div className="card stack">
          <h3>Currency converter</h3>
          <div className="form-grid">
            <Input label="Amount" type="number" min="0" value={conv.amount} onChange={(e) => setConv({ ...conv, amount: e.target.value, result: null })} />
            <div />
            <Select label="From" value={conv.from} onChange={(e) => setConv({ ...conv, from: e.target.value, result: null })} options={CURRENCIES} />
            <Select label="To" value={conv.to} onChange={(e) => setConv({ ...conv, to: e.target.value, result: null })} options={CURRENCIES} />
          </div>
          <div><Button icon={RefreshCw} onClick={convert}>Convert</Button></div>
          {conv.result && <div><div className="price">{conv.result.converted} {conv.result.to}</div><div className="xs muted">Rate {conv.result.rate} · {conv.result.notice}</div></div>}
        </div>
      </div>
    </div>
  );
}
