import { useState } from 'react';
import { Plus } from 'lucide-react';
import { bookingApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useAuth } from '../../context/AuthContext';
import { ErrorState, Loading, PageHeader, Tabs } from '../../components/ui/primitives';
import BookingFormModal from '../../components/booking/BookingFormModal';
import BookingList from '../../components/booking/BookingList';

/** All booking records across trips (history + upcoming). */
export default function Bookings() {
  const { user } = useAuth();
  const [status, setStatus] = useState('');
  const [editing, setEditing] = useState(null);
  const [creating, setCreating] = useState(false);
  const { data, loading, error, reload } = useAsync(() => bookingApi.mine({ status }), [status]);
  return (
    <div className="container">
      <PageHeader eyebrow="Booking records" title="Every ticket, PNR and stay - in one place"
        subtitle="Record bookings you made with providers. Update statuses as plans change; TravelMate reminds you before confirmed bookings start."
        actions={<button className="btn btn-primary" onClick={() => setCreating(true)}><Plus size={16} /> Record a booking</button>} />
      <div className="mb-2"><Tabs value={status} onChange={setStatus} tabs={[{ value: '', label: 'All' }, { value: 'PLANNED', label: 'Planned' }, { value: 'CONFIRMED', label: 'Confirmed' }, { value: 'COMPLETED', label: 'Completed' }, { value: 'CANCELLED', label: 'Cancelled' }]} /></div>
      {error ? <ErrorState error={error} onRetry={reload} /> : loading && !data ? <Loading /> : (
        <BookingList bookings={data} onChanged={reload} onEdit={setEditing} currentUserId={user.id}
          emptyAction={<button className="btn btn-primary" onClick={() => setCreating(true)}>Record your first booking</button>} />
      )}
      <BookingFormModal open={creating || !!editing} booking={editing} onClose={() => { setCreating(false); setEditing(null); }} onSaved={reload} />
    </div>
  );
}
