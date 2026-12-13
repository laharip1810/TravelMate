import { useState } from 'react';
import { MessageSquareQuote } from 'lucide-react';
import { reviewApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { Avatar, Button, EmptyState, Rating, StarInput, Skeleton } from '../ui/primitives';
import { Input, Textarea } from '../ui/Form';
import { relative } from '../../utils/format';

export default function ReviewsSection({ targetType, targetId }) {
  const { isAuthenticated, user } = useAuth();
  const toast = useToast();
  const { data, loading, reload } = useAsync(() => reviewApi.list(targetType, targetId), [targetType, targetId]);
  const [form, setForm] = useState({ rating: 5, title: '', body: '' });
  const [saving, setSaving] = useState(false);
  const mine = data?.reviews?.find((r) => r.userId === user?.id);

  const submit = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      await reviewApi.create({ targetType, targetId, ...form });
      toast.success('Thanks for your review!');
      setForm({ rating: 5, title: '', body: '' });
      reload();
    } catch (err) { toast.error(err); } finally { setSaving(false); }
  };

  return (
    <div className="card">
      <div className="card-title">
        <h3>Reviews</h3>
        {data && <span className="row"><Rating value={data.averageRating} /> <span className="small muted">{data.count} review{data.count !== 1 ? 's' : ''}</span></span>}
      </div>
      {isAuthenticated && !mine && (
        <form onSubmit={submit} className="stack mb-2" style={{ padding: 16, background: 'var(--ivory)', borderRadius: 14 }}>
          <StarInput value={form.rating} onChange={(rating) => setForm({ ...form, rating })} />
          <Input placeholder="Title (optional)" value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} maxLength={160} />
          <Textarea placeholder="Share your experience…" value={form.body} onChange={(e) => setForm({ ...form, body: e.target.value })} maxLength={3000} />
          <div><Button variant="primary" type="submit" loading={saving}>Post review</Button></div>
        </form>
      )}
      {loading && !data ? <Skeleton height={80} /> : data?.reviews?.length ? (
        <div className="stack">
          {data.reviews.map((r) => (
            <div key={r.id} className="row" style={{ alignItems: 'flex-start' }}>
              <Avatar name={r.userName} url={r.avatarUrl} />
              <div className="grow">
                <div className="between"><strong>{r.userName}</strong><span className="xs muted">{relative(r.createdAt)}</span></div>
                <Rating value={r.rating} />
                {r.title && <div className="bold mt-2">{r.title}</div>}
                {r.body && <p className="small muted" style={{ margin: '4px 0 0' }}>{r.body}</p>}
              </div>
            </div>
          ))}
        </div>
      ) : <EmptyState icon={MessageSquareQuote} title="No reviews yet">{isAuthenticated ? 'Be the first to share your experience.' : 'Log in to write the first review.'}</EmptyState>}
    </div>
  );
}
