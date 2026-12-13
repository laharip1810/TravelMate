import { useState } from 'react';
import { adminApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useToast } from '../../context/ToastContext';
import { Badge, Button, ErrorState, Loading, Pagination, Rating, StatusBadge, Tabs } from '../../components/ui/primitives';
import { relative, titleCase } from '../../utils/format';

export default function AdminReviews() {
  const toast = useToast();
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const { data, loading, error, reload } = useAsync(() => adminApi.reviews({ status, page, size: 20 }), [status, page]);
  const moderate = async (r, s) => { try { await adminApi.moderateReview(r.id, s); toast.success(s === 'HIDDEN' ? 'Review hidden' : 'Review restored'); reload(); } catch (e) { toast.error(e); } };
  const remove = async (r) => { if (!window.confirm('Delete this review permanently?')) return; try { await adminApi.deleteReview(r.id); reload(); } catch (e) { toast.error(e); } };
  return (
    <div>
      <div className="mb-6"><Tabs value={status} onChange={(s) => { setStatus(s); setPage(0); }} tabs={[{ value: '', label: 'All' }, { value: 'VISIBLE', label: 'Visible' }, { value: 'HIDDEN', label: 'Hidden' }]} /></div>
      {error ? <ErrorState error={error} onRetry={reload} /> : loading && !data ? <Loading /> : (
        <div className="stack">
          {data.content.map((r) => (
            <div key={r.id} className="card">
              <div className="between">
                <div className="row-wrap"><Badge tone="teal">{titleCase(r.targetType)}</Badge><strong>{r.targetName}</strong><Rating value={r.rating} /><StatusBadge status={r.status} /></div>
                <div className="row">{r.status === 'VISIBLE' ? <Button size="sm" onClick={() => moderate(r, 'HIDDEN')}>Hide</Button> : <Button size="sm" onClick={() => moderate(r, 'VISIBLE')}>Restore</Button>}
                  <Button size="sm" variant="danger" onClick={() => remove(r)}>Delete</Button></div>
              </div>
              <div className="small mt-2"><strong>{r.title}</strong> {r.body}</div>
              <div className="xs muted mt-2">by {r.userName} · {relative(r.createdAt)}</div>
            </div>
          ))}
          {!data.content.length && <p className="muted center">No reviews.</p>}
          <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
        </div>
      )}
    </div>
  );
}
