import { Link } from 'react-router-dom';
import { Heart, Trash2 } from 'lucide-react';
import { favouriteApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useToast } from '../../context/ToastContext';
import { EmptyState, ErrorState, Loading, PageHeader } from '../../components/ui/primitives';
import WikiImage from '../../components/media/WikiImage';
import { titleCase } from '../../utils/format';

/** Saved places: destinations, stays and activities the traveller hearted. */
export default function Saved() {
  const toast = useToast();
  const { data, loading, error, reload } = useAsync(() => favouriteApi.list(), []);
  const remove = async (f) => {
    try { await favouriteApi.remove(f.targetType, f.targetId); toast.success('Removed'); reload(); } catch (e) { toast.error(e); }
  };
  const link = (f) => (f.link?.startsWith('/destinations') ? `/app${f.link}` : f.link || '/app/discover');
  return (
    <div className="container">
      <PageHeader eyebrow="Saved places" title="Your wishlist of India" subtitle="Places you've hearted while exploring - ready to turn into a trip." />
      {error ? <ErrorState error={error} onRetry={reload} /> : loading && !data ? <Loading /> : data.length === 0 ? (
        <EmptyState icon={Heart} title="Nothing saved yet" action={<Link to="/app/discover" className="btn btn-primary">Explore destinations</Link>}>Tap the heart on any destination to keep it here.</EmptyState>
      ) : (
        <div className="saved-grid">
          {data.map((f) => (
            <div key={f.id} className="saved-card">
              <Link to={link(f)} className="saved-img"><WikiImage title={f.wikipediaTitle} src={f.imageUrl} name={f.name} /></Link>
              <div className="saved-body">
                <span className="xs faint">{titleCase(f.targetType)}</span>
                <Link to={link(f)} className="bold">{f.name}</Link>
                <span className="small muted">{f.subtitle}</span>
              </div>
              <div className="row-wrap" style={{ padding: '0 14px 14px' }}>
                {f.targetType === 'DESTINATION' && <Link className="btn btn-sm btn-primary" to={`/app/trips/new?destinationId=${f.targetId}`}>Plan a trip</Link>}
                <button className="btn btn-sm btn-ghost" onClick={() => remove(f)} aria-label={`Remove ${f.name}`}><Trash2 size={14} /></button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
