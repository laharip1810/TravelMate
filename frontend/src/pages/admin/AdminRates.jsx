import { useState } from 'react';
import { adminApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useToast } from '../../context/ToastContext';
import { Alert, ErrorState, Loading, StatusBadge } from '../../components/ui/primitives';
import { dateTime } from '../../utils/format';

/** Configured exchange rates (base USD). TravelMate never fetches live rates. */
export default function AdminRates() {
  const toast = useToast();
  const { data, loading, error, reload } = useAsync(() => adminApi.rates(), []);
  const [edits, setEdits] = useState({});
  if (loading && !data) return <Loading />;
  if (error) return <ErrorState error={error} onRetry={reload} />;
  const save = async (currency) => {
    try {
      await adminApi.setRate(currency, edits[currency]);
      toast.success(`Updated 1 USD = ${edits[currency]} ${currency}`);
      setEdits((e) => ({ ...e, [currency]: undefined }));
      reload();
    } catch (e) { toast.error(e); }
  };
  return (
    <div className="stack">
      <Alert tone="info" title="How rates work">
        Rates are stored as “1 USD = x units”. Seeded values are approximate <strong>demo</strong> rates; when you save a value it becomes a
        <strong> manual</strong> rate with today's date. New expenses use the current rate and keep it, so old expenses never change.
      </Alert>
      <div className="table-wrap">
        <table className="table">
          <thead><tr><th>Currency</th><th>1 USD =</th><th>Source</th><th>Updated</th><th>New value</th><th /></tr></thead>
          <tbody>
            {data.map((r) => (
              <tr key={r.currency}>
                <td className="bold">{r.currency}</td>
                <td>{Number(r.perUsd)}</td>
                <td><StatusBadge status={r.source} /></td>
                <td className="small muted">{dateTime(r.updatedAt)}</td>
                <td>{r.currency !== 'USD' && <input className="input" style={{ maxWidth: 150 }} type="number" min="0" step="any" value={edits[r.currency] ?? ''} onChange={(e) => setEdits({ ...edits, [r.currency]: e.target.value })} aria-label={`New rate for ${r.currency}`} />}</td>
                <td>{r.currency !== 'USD' && <button className="btn btn-sm btn-primary" disabled={!edits[r.currency]} onClick={() => save(r.currency)}>Save</button>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
