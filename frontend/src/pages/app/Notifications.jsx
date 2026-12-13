import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Bell, CheckCheck, Trash2 } from 'lucide-react';
import { notificationApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useToast } from '../../context/ToastContext';
import { Badge, Button, EmptyState, ErrorState, Loading, PageHeader, Pagination, Tabs } from '../../components/ui/primitives';
import { dateTime, relative, titleCase } from '../../utils/format';

const TONE = { BUDGET_WARNING: 'warning', BOOKING_STATUS: 'success', ITINERARY_CONFLICT: 'warning', INVITATION: 'gold', TRIP_REMINDER: 'info', UPCOMING_ACTIVITY: 'info', EXPENSE_UPDATE: 'info', ACTIVITY_SUGGESTION: 'gold' };

export default function Notifications() {
  const toast = useToast();
  const [tab, setTab] = useState('all');
  const [page, setPage] = useState(0);
  const { data, loading, error, reload, setData } = useAsync(() => notificationApi.list({ unreadOnly: tab === 'unread', page, size: 20 }), [tab, page]);

  const toggle = async (n) => {
    try {
      const u = await notificationApi.markRead(n.id, !n.read);
      setData((d) => ({ ...d, content: d.content.map((x) => (x.id === n.id ? u : x)) }));
    } catch (e) { toast.error(e); }
  };
  const readAll = async () => { try { await notificationApi.readAll(); reload(); toast.success('All caught up'); } catch (e) { toast.error(e); } };
  const remove = async (n) => { try { await notificationApi.remove(n.id); reload(); } catch (e) { toast.error(e); } };

  return (
    <div className="container">
      <PageHeader eyebrow="Inbox" title="Notifications" subtitle="Invitations, booking status changes, expenses, budget warnings and reminders."
        actions={<Button icon={CheckCheck} onClick={readAll}>Mark all as read</Button>} />
      <div className="mb-6"><Tabs value={tab} onChange={(t) => { setTab(t); setPage(0); }} tabs={[{ value: 'all', label: 'All' }, { value: 'unread', label: 'Unread' }]} /></div>
      {error ? <ErrorState error={error} onRetry={reload} /> : loading && !data ? <Loading /> : data.content.length ? (
        <div className="card card-flush">
          {data.content.map((n) => (
            <div key={n.id} className="between" style={{ padding: '16px 20px', borderBottom: '1px solid var(--ink-100)', background: n.read ? undefined : '#f6fcfa' }}>
              <div className="row" style={{ alignItems: 'flex-start' }}>
                <span className="stat-icon" style={{ width: 40, height: 40 }}><Bell size={18} /></span>
                <div>
                  <div className="row-wrap"><strong>{n.title}</strong><Badge tone={TONE[n.type] || 'teal'}>{titleCase(n.type)}</Badge>{!n.read && <Badge tone="info">New</Badge>}</div>
                  <div className="small">{n.message}</div>
                  <div className="xs muted" title={dateTime(n.createdAt)}>{relative(n.createdAt)}{n.link && <> · <Link to={n.link} style={{ color: 'var(--teal-700)' }} onClick={() => !n.read && toggle(n)}>Open</Link></>}</div>
                </div>
              </div>
              <div className="row">
                <Button size="sm" variant="ghost" onClick={() => toggle(n)}>{n.read ? 'Mark unread' : 'Mark read'}</Button>
                <Button size="sm" variant="ghost" icon={Trash2} onClick={() => remove(n)} aria-label="Delete notification" />
              </div>
            </div>
          ))}
        </div>
      ) : <EmptyState icon={Bell} title="No notifications">We'll let you know about invitations, bookings and budget alerts.</EmptyState>}
      {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}
    </div>
  );
}
