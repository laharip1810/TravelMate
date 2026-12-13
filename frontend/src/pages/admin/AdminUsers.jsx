import { useState } from 'react';
import { Search } from 'lucide-react';
import { adminApi } from '../../api';
import { useAsync, useDebounce } from '../../hooks/useAsync';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { Avatar, Badge, Button, ErrorState, Loading, Pagination } from '../../components/ui/primitives';
import { date } from '../../utils/format';

export default function AdminUsers() {
  const toast = useToast();
  const { user: me } = useAuth();
  const [q, setQ] = useState('');
  const dq = useDebounce(q);
  const [page, setPage] = useState(0);
  const { data, loading, error, reload, setData } = useAsync(() => adminApi.users({ q: dq, page, size: 20 }), [dq, page]);
  const replace = (u) => setData((d) => ({ ...d, content: d.content.map((x) => (x.id === u.id ? u : x)) }));

  const toggleAdmin = async (u) => {
    const isAdmin = u.roles.includes('ADMIN');
    try { replace(await adminApi.setRoles(u.id, isAdmin ? ['ROLE_TRAVELER'] : ['ROLE_TRAVELER', 'ROLE_ADMIN'])); toast.success('Roles updated'); } catch (e) { toast.error(e); }
  };
  const toggleEnabled = async (u) => {
    try { replace(await adminApi.setStatus(u.id, !u.enabled)); toast.success(u.enabled ? 'User disabled' : 'User enabled'); } catch (e) { toast.error(e); }
  };

  return (
    <div>
      <div className="card mb-6"><div className="input-icon" style={{ maxWidth: 420 }}><Search size={16} /><input className="input" placeholder="Search name or email" value={q} onChange={(e) => { setQ(e.target.value); setPage(0); }} aria-label="Search users" /></div></div>
      {error ? <ErrorState error={error} onRetry={reload} /> : loading && !data ? <Loading /> : (
        <>
          <div className="table-wrap"><table className="table">
            <thead><tr><th>User</th><th>Roles</th><th>Currency</th><th>Joined</th><th>Status</th><th /></tr></thead>
            <tbody>{data.content.map((u) => (
              <tr key={u.id}>
                <td><div className="row"><Avatar name={u.fullName} url={u.avatarUrl} size={34} /><div><div className="bold">{u.fullName}</div><div className="xs muted">{u.email}</div></div></div></td>
                <td>{u.roles.map((r) => <Badge key={r} tone={r === 'ADMIN' ? 'gold' : 'teal'}>{r}</Badge>)}</td>
                <td>{u.preferences?.preferredCurrency}</td>
                <td className="nowrap">{date(u.createdAt)}</td>
                <td><Badge tone={u.enabled ? 'success' : 'danger'}>{u.enabled ? 'Active' : 'Disabled'}</Badge></td>
                <td className="nowrap">{u.id !== me.id && <>
                  <Button size="sm" onClick={() => toggleAdmin(u)}>{u.roles.includes('ADMIN') ? 'Revoke admin' : 'Make admin'}</Button>{' '}
                  <Button size="sm" variant={u.enabled ? 'danger' : 'outline'} onClick={() => toggleEnabled(u)}>{u.enabled ? 'Disable' : 'Enable'}</Button></>}</td>
              </tr>
            ))}</tbody>
          </table></div>
          <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
        </>
      )}
    </div>
  );
}
