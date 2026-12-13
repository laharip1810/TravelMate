import { useState } from 'react';
import { MessageSquareQuote, Pencil, Trash2 } from 'lucide-react';
import { reviewApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useToast } from '../../context/ToastContext';
import { Badge, Button, EmptyState, Loading, PageHeader, Rating, StarInput, StatusBadge } from '../../components/ui/primitives';
import { Modal } from '../../components/ui/Modal';
import { Input, Textarea } from '../../components/ui/Form';
import { relative, titleCase } from '../../utils/format';

export default function Reviews() {
  const toast = useToast();
  const { data, loading, reload } = useAsync(() => reviewApi.mine(), []);
  const [editing, setEditing] = useState(null);
  const save = async () => {
    try { await reviewApi.update(editing.id, { rating: editing.rating, title: editing.title, body: editing.body }); toast.success('Review updated'); setEditing(null); reload(); } catch (e) { toast.error(e); }
  };
  const remove = async (r) => { try { await reviewApi.remove(r.id); toast.success('Review deleted'); reload(); } catch (e) { toast.error(e); } };
  return (
    <div className="container">
      <PageHeader eyebrow="Your voice" title="My reviews" subtitle="Reviews you've written for destinations, hotels and activities." />
      {loading && !data ? <Loading /> : data?.length ? (
        <div className="stack">{data.map((r) => (
          <div key={r.id} className="card">
            <div className="between">
              <div className="row-wrap"><Badge tone="teal">{titleCase(r.targetType)}</Badge><strong>{r.targetName}</strong><Rating value={r.rating} />{r.status === 'HIDDEN' && <StatusBadge status="HIDDEN" />}</div>
              <div className="row"><span className="xs muted">{relative(r.updatedAt)}</span>
                <Button size="sm" variant="ghost" icon={Pencil} onClick={() => setEditing({ ...r, title: r.title || '', body: r.body || '' })} aria-label="Edit" />
                <Button size="sm" variant="ghost" icon={Trash2} onClick={() => remove(r)} aria-label="Delete" /></div>
            </div>
            {r.title && <div className="bold mt-2">{r.title}</div>}
            {r.body && <p className="small muted" style={{ margin: 0 }}>{r.body}</p>}
            {r.status === 'HIDDEN' && <p className="xs" style={{ color: 'var(--danger)' }}>Hidden by a moderator.</p>}
          </div>
        ))}</div>
      ) : <EmptyState icon={MessageSquareQuote} title="No reviews yet">Review destinations, hotels and activities from their detail pages.</EmptyState>}
      <Modal open={!!editing} onClose={() => setEditing(null)} title="Edit review" footer={<><Button onClick={() => setEditing(null)}>Cancel</Button><Button variant="primary" onClick={save}>Save</Button></>}>
        {editing && <div className="stack"><StarInput value={editing.rating} onChange={(rating) => setEditing({ ...editing, rating })} />
          <Input label="Title" value={editing.title} onChange={(e) => setEditing({ ...editing, title: e.target.value })} />
          <Textarea label="Review" value={editing.body} onChange={(e) => setEditing({ ...editing, body: e.target.value })} /></div>}
      </Modal>
    </div>
  );
}
