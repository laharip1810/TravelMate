import { useState } from 'react';
import { useOutletContext } from 'react-router-dom';
import { MailPlus, Trash2, UserMinus } from 'lucide-react';
import { groupApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useToast } from '../../context/ToastContext';
import { useAuth } from '../../context/AuthContext';
import { Alert, Avatar, Button, EmptyState, Loading, StatusBadge } from '../../components/ui/primitives';
import { Input, Select, Textarea } from '../../components/ui/Form';
import { relative } from '../../utils/format';

export default function GroupMembers() {
  const { trip, isOwner, reloadTrip } = useOutletContext();
  const toast = useToast();
  const { user } = useAuth();
  const members = useAsync(() => groupApi.members(trip.id), [trip.id]);
  const invites = useAsync(() => groupApi.invitations(trip.id), [trip.id]);
  const [form, setForm] = useState({ email: '', role: 'MEMBER', message: '' });
  const [sending, setSending] = useState(false);

  const invite = async (e) => {
    e.preventDefault();
    setSending(true);
    try {
      await groupApi.invite(trip.id, form);
      toast.success(`Invitation sent to ${form.email}`);
      setForm({ email: '', role: 'MEMBER', message: '' });
      invites.reload();
    } catch (err) { toast.error(err); } finally { setSending(false); }
  };
  const changeRole = async (m, role) => {
    try { await groupApi.updateRole(trip.id, m.id, role); members.reload(); toast.success('Role updated'); } catch (e) { toast.error(e); }
  };
  const remove = async (m) => {
    try { await groupApi.removeMember(trip.id, m.id); members.reload(); reloadTrip(); toast.success(m.userId === user.id ? 'You left the trip' : 'Member removed'); } catch (e) { toast.error(e); }
  };
  const cancelInvite = async (i) => {
    try { await groupApi.cancelInvitation(trip.id, i.id); invites.reload(); } catch (e) { toast.error(e); }
  };

  if (members.loading && !members.data) return <Loading />;
  return (
    <div className="grid grid-main-side">
      <div className="stack">
        <div className="card">
          <h3>Members</h3>
          <Alert tone="info" className="mb-4">Owner: full control · Member: edit itinerary, expenses and bookings · Viewer: read-only, can comment. Permissions are enforced by the server.</Alert>
          <div className="stack-sm">
            {members.data?.map((m) => (
              <div key={m.id} className="between" style={{ padding: '8px 0', borderBottom: '1px solid var(--ink-100)' }}>
                <div className="row"><Avatar name={m.fullName} url={m.avatarUrl} /><div><div className="bold">{m.fullName}{m.userId === user.id && ' (you)'}</div><div className="xs muted">{m.email} · joined {relative(m.joinedAt)}</div></div></div>
                <div className="row">
                  {isOwner && m.role !== 'OWNER' ? (
                    <select className="select" style={{ height: 34, width: 120 }} value={m.role} onChange={(e) => changeRole(m, e.target.value)} aria-label="Role">
                      <option value="MEMBER">Member</option><option value="VIEWER">Viewer</option>
                    </select>
                  ) : <StatusBadge status={m.role} />}
                  {m.role !== 'OWNER' && (isOwner || m.userId === user.id) && (
                    <Button size="sm" variant="ghost" icon={UserMinus} onClick={() => remove(m)} aria-label={m.userId === user.id ? 'Leave trip' : 'Remove member'} />
                  )}
                </div>
              </div>
            ))}
          </div>
        </div>
        <div className="card">
          <h3>Invitations</h3>
          {invites.data?.length ? (
            <div className="table-wrap"><table className="table">
              <thead><tr><th>Email</th><th>Role</th><th>Status</th><th>Sent</th><th /></tr></thead>
              <tbody>{invites.data.map((i) => (
                <tr key={i.id}><td>{i.invitedEmail}</td><td><StatusBadge status={i.role} /></td><td><StatusBadge status={i.status} /></td><td className="xs">{relative(i.createdAt)}</td>
                  <td>{isOwner && i.status === 'PENDING' && <button className="btn btn-ghost btn-sm btn-icon" onClick={() => cancelInvite(i)} aria-label="Cancel invitation"><Trash2 size={14} /></button>}</td></tr>
              ))}</tbody>
            </table></div>
          ) : <EmptyState title="No invitations sent" />}
        </div>
      </div>
      {isOwner ? (
        <form className="card stack" onSubmit={invite}>
          <h3><MailPlus size={20} style={{ verticalAlign: -3 }} /> Invite friends & family</h3>
          <Input label="Email" type="email" required value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} hint="If they don't have an account yet, the invite appears when they sign up with this email." />
          <Select label="Role" value={form.role} onChange={(e) => setForm({ ...form, role: e.target.value })} options={[{ value: 'MEMBER', label: 'Member (can edit)' }, { value: 'VIEWER', label: 'Viewer (read-only)' }]} />
          <Textarea label="Message (optional)" rows={3} value={form.message} onChange={(e) => setForm({ ...form, message: e.target.value })} />
          <Button type="submit" variant="primary" loading={sending}>Send invitation</Button>
          <p className="xs muted" style={{ margin: 0 }}>Invitations are delivered as in-app notifications (no email server is configured).</p>
        </form>
      ) : <Alert tone="info">Only the trip owner can invite new members.</Alert>}
    </div>
  );
}
