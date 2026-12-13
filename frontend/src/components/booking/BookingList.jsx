import { useState } from 'react';
import { CalendarPlus, ExternalLink, Pencil, Receipt, Trash2, TrainFront, Plane, BedDouble, Bus, Car, Ticket } from 'lucide-react';
import { bookingApi } from '../../api';
import { useToast } from '../../context/ToastContext';
import { EmptyState, StatusBadge } from '../ui/primitives';
import { ConfirmDialog } from '../ui/Modal';
import { BOOKING_STATUSES } from '../../utils/constants';
import { date, money, titleCase } from '../../utils/format';

const ICONS = { TRAIN: TrainFront, FLIGHT: Plane, HOTEL: BedDouble, BUS: Bus, CAB: Car, RENTAL: Car };
const when = (v) => (v ? `${date(v, { day: 'numeric', month: 'short', year: 'numeric' })} · ${v.slice(11, 16)}` : 'Date not set');

/** Booking records as "tickets" with status changes and hand-offs to the itinerary and budget. */
export default function BookingList({ bookings, onChanged, onEdit, currentUserId, emptyAction }) {
  const toast = useToast();
  const [deleting, setDeleting] = useState(null);
  const [busy, setBusy] = useState(null);

  const run = async (id, fn, msg) => {
    setBusy(id);
    try { await fn(); toast.success(msg); onChanged?.(); } catch (e) { toast.error(e); } finally { setBusy(null); }
  };

  if (!bookings.length) {
    return <EmptyState icon={Ticket} title="No booking records yet" action={emptyAction}>Booked a train on IRCTC or a hotel on a booking site? Record the reference here so the whole group can see it.</EmptyState>;
  }
  return (
    <div className="ticket-stack">
      {bookings.map((b) => {
        const Icon = ICONS[b.bookingType] || Ticket;
        const mine = !currentUserId || b.ownerId === currentUserId;
        return (
          <article key={b.id} className={`booking-ticket status-${b.status.toLowerCase()}`}>
            <div className="bt-icon"><Icon size={22} /><span>{titleCase(b.bookingType)}</span></div>
            <div className="bt-main">
              <div className="between" style={{ alignItems: 'flex-start' }}>
                <div className="grow">
                  <strong className="bt-title">{b.title}</strong>
                  <div className="xs faint">{b.tripName ? `${b.tripName} · ` : ''}{b.providerName || 'Provider not noted'}{b.ownerName && !mine ? ` · recorded by ${b.ownerName}` : ''}</div>
                </div>
                <StatusBadge status={b.status} />
              </div>
              <div className="bt-route">
                <div><span className="xs faint">{b.bookingType === 'HOTEL' ? 'Check-in' : 'Departs'}</span><strong>{when(b.startAt)}</strong>{b.fromLocation && <span className="small">{b.fromLocation}</span>}</div>
                <div className="bt-line" aria-hidden />
                <div><span className="xs faint">{b.bookingType === 'HOTEL' ? 'Check-out' : 'Arrives'}</span><strong>{when(b.endAt)}</strong>{b.toLocation && <span className="small">{b.toLocation}</span>}</div>
              </div>
              <div className="row-wrap small">
                {b.referenceNumber && <span className="ref">{b.referenceNumber}</span>}
                <span className="muted">{b.travellerCount} traveller{b.travellerCount > 1 ? 's' : ''}</span>
                {b.amount != null && <span className="muted">{money(b.amount, b.currency)} paid</span>}
                {b.notes && <span className="faint">· {b.notes}</span>}
              </div>
              {mine && (
                <div className="row-wrap bt-actions">
                  <select className="input select" style={{ width: 'auto', height: 34 }} value={b.status} disabled={busy === b.id}
                    onChange={(e) => run(b.id, () => bookingApi.setStatus(b.id, e.target.value), `Marked as ${titleCase(e.target.value)}`)} aria-label="Status">
                    {BOOKING_STATUSES.map((s) => <option key={s} value={s}>{titleCase(s)}</option>)}
                  </select>
                  {b.tripId && !b.itineraryItemId && <button className="btn btn-sm" disabled={busy === b.id} onClick={() => run(b.id, () => bookingApi.addToItinerary(b.id), 'Added to the itinerary')}><CalendarPlus size={14} /> Add to itinerary</button>}
                  {b.tripId && b.amount != null && !b.expenseId && <button className="btn btn-sm" disabled={busy === b.id} onClick={() => run(b.id, () => bookingApi.recordExpense(b.id), 'Recorded as a trip expense')}><Receipt size={14} /> Record as expense</button>}
                  {b.itineraryItemId && <span className="badge badge-teal">In itinerary</span>}
                  {b.expenseId && <span className="badge badge-forest">In expenses</span>}
                  {b.providerUrl && <a className="btn btn-sm btn-ghost" href={b.providerUrl} target="_blank" rel="noreferrer"><ExternalLink size={14} /> Provider</a>}
                  <button className="btn btn-sm btn-ghost" onClick={() => onEdit(b)} aria-label="Edit"><Pencil size={14} /></button>
                  <button className="btn btn-sm btn-ghost" onClick={() => setDeleting(b)} aria-label="Delete"><Trash2 size={14} /></button>
                </div>
              )}
            </div>
          </article>
        );
      })}
      <ConfirmDialog open={!!deleting} danger title="Delete this booking record?" confirmLabel="Delete"
        message="This only deletes TravelMate's note. It does not cancel anything with the provider - do that on their website."
        onClose={() => setDeleting(null)} onConfirm={() => { const b = deleting; setDeleting(null); run(b.id, () => bookingApi.remove(b.id), 'Record deleted'); }} />
    </div>
  );
}
