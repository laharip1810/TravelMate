import { useMemo, useState } from 'react';
import { Link, useOutletContext } from 'react-router-dom';
import { Plus, TrainFront, BedDouble } from 'lucide-react';
import { bookingApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useAuth } from '../../context/AuthContext';
import { Alert, ErrorState, Loading } from '../../components/ui/primitives';
import BookingFormModal from '../../components/booking/BookingFormModal';
import BookingList from '../../components/booking/BookingList';

export default function TripBookings() {
  const { trip, canEdit } = useOutletContext();
  const { user } = useAuth();
  const [editing, setEditing] = useState(null);
  const [creating, setCreating] = useState(false);
  const { data, loading, error, reload } = useAsync(() => bookingApi.forTrip(trip.id), [trip.id]);
  const preset = useMemo(() => ({ tripId: trip.id, currency: trip.currency, travellerCount: trip.travellerCount }), [trip]);
  if (loading && !data) return <Loading />;
  if (error) return <ErrorState error={error} onRetry={reload} />;
  return (
    <div className="stack">
      <div className="between">
        <div><h2 style={{ margin: 0 }}>Bookings for this trip</h2><p className="muted small" style={{ margin: 0 }}>Stays, trains, flights and buses booked with providers - recorded by the group.</p></div>
        <div className="row-wrap">
          <Link className="btn" to={`/app/transport?to=${encodeURIComponent(trip.destinationName)}`}><TrainFront size={16} /> Find transport</Link>
          {trip.destinationId && <Link className="btn" to={`/app/stays?destinationId=${trip.destinationId}`}><BedDouble size={16} /> Find stays</Link>}
          {canEdit && <button className="btn btn-primary" onClick={() => setCreating(true)}><Plus size={16} /> Record a booking</button>}
        </div>
      </div>
      {!canEdit && <Alert tone="info">You're a viewer on this trip, so you can see the group's booking records but not add them.</Alert>}
      <BookingList bookings={data} onChanged={reload} onEdit={setEditing} currentUserId={user.id}
        emptyAction={canEdit && <button className="btn btn-primary" onClick={() => setCreating(true)}>Record a booking</button>} />
      <BookingFormModal open={creating || !!editing} booking={editing} preset={preset} onClose={() => { setCreating(false); setEditing(null); }} onSaved={reload} />
    </div>
  );
}
