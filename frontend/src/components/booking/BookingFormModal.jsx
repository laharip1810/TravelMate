import { useEffect, useState } from 'react';
import { bookingApi, transportApi, tripApi } from '../../api';
import { Modal } from '../ui/Modal';
import { Alert, Button } from '../ui/primitives';
import { Input, Select, Textarea } from '../ui/Form';
import { useToast } from '../../context/ToastContext';
import { BOOKING_STATUSES, BOOKING_TYPES, CURRENCIES } from '../../utils/constants';
import { titleCase } from '../../utils/format';

const blank = (preset = {}) => ({
  tripId: '', hotelId: '', bookingType: 'TRAIN', status: 'PLANNED', title: '', providerName: '', providerUrl: '', referenceNumber: '',
  fromLocation: '', toLocation: '', startAt: '', endAt: '', travellerCount: 1, amount: '', currency: 'INR', notes: '', ...preset,
});

const toForm = (b) => blank(Object.fromEntries(Object.entries(b).map(([k, v]) => [k, v ?? ''])));

/**
 * Create / edit a booking record. TravelMate only stores what you booked elsewhere - nothing is reserved or paid here.
 */
export default function BookingFormModal({ open, onClose, onSaved, booking, preset }) {
  const toast = useToast();
  const [form, setForm] = useState(blank());
  const [trips, setTrips] = useState([]);
  const [providers, setProviders] = useState([]);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    if (!open) return;
    setError(null);
    setForm(booking ? { ...toForm(booking), startAt: booking.startAt?.slice(0, 16) || '', endAt: booking.endAt?.slice(0, 16) || '' } : blank(preset));
    tripApi.list().then((l) => setTrips(l.filter((t) => t.myRole !== 'VIEWER'))).catch(() => {});
    transportApi.providers().then(setProviders).catch(() => {});
    // Reset only when the dialog opens (preset objects are often created inline by callers).
  }, [open, booking]); // eslint-disable-line react-hooks/exhaustive-deps

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const pickProvider = (name) => {
    const p = providers.find((x) => x.name === name);
    setForm({ ...form, providerName: name, providerUrl: p?.website || form.providerUrl });
  };
  const trip = trips.find((t) => String(t.id) === String(form.tripId));

  const save = async (e) => {
    e?.preventDefault();
    if (!form.title.trim()) { setError('Give the booking a short title, e.g. “Hyderabad → Goa train”.'); return; }
    setSaving(true);
    setError(null);
    const body = {
      ...form,
      tripId: form.tripId ? Number(form.tripId) : null,
      hotelId: form.hotelId ? Number(form.hotelId) : null,
      travellerCount: Number(form.travellerCount) || 1,
      amount: form.amount === '' ? null : form.amount,
      startAt: form.startAt ? `${form.startAt}:00`.slice(0, 19) : null,
      endAt: form.endAt ? `${form.endAt}:00`.slice(0, 19) : null,
      currency: form.currency || trip?.currency || 'INR',
    };
    ['providerName', 'providerUrl', 'referenceNumber', 'fromLocation', 'toLocation', 'notes'].forEach((k) => { if (body[k] === '') body[k] = null; });
    try {
      const saved = booking ? await bookingApi.update(booking.id, body) : await bookingApi.create(body);
      toast.success(booking ? 'Booking record updated' : 'Booking record saved');
      onSaved?.(saved);
      onClose();
    } catch (err) {
      setError(err.fieldErrors ? Object.values(err.fieldErrors).join(' ') : err.message);
    } finally { setSaving(false); }
  };

  const isStay = form.bookingType === 'HOTEL';
  const providerOptions = providers.filter((p) => ({ TRAIN: ['TRAIN'], FLIGHT: ['FLIGHT'], BUS: ['BUS'], CAB: ['LOCAL'], RENTAL: ['RENTAL'] }[form.bookingType] || []).includes(p.transportType));

  return (
    <Modal open={open} onClose={onClose} size="lg" title={booking ? 'Edit booking record' : 'Record a booking'}
      footer={<><Button onClick={onClose}>Cancel</Button><Button variant="primary" loading={saving} onClick={save}>Save record</Button></>}>
      <form className="form-grid" onSubmit={save}>
        <div className="span-2"><Alert tone="info">Book with the provider first (IRCTC, an airline, the hotel or a booking site), then note the details here. TravelMate does not make reservations or take payments.</Alert></div>
        {error && <div className="span-2"><Alert tone="danger">{error}</Alert></div>}
        <Select label="Type" value={form.bookingType} onChange={set('bookingType')} options={BOOKING_TYPES.map((t) => ({ value: t, label: titleCase(t) }))} />
        <Select label="Status" value={form.status} onChange={set('status')} options={BOOKING_STATUSES.map((s) => ({ value: s, label: titleCase(s) }))} />
        <Input className="span-2" label="Title" value={form.title} onChange={set('title')} placeholder={isStay ? 'e.g. Homestay in Munnar' : 'e.g. Secunderabad → Madgaon'} />
        <Select label="Trip (optional)" value={form.tripId} onChange={set('tripId')} options={[{ value: '', label: 'Not linked to a trip' }, ...trips.map((t) => ({ value: t.id, label: t.name }))]} />
        <Input label="Reference / PNR" value={form.referenceNumber} onChange={set('referenceNumber')} placeholder={isStay ? 'Confirmation number' : 'PNR or ticket number'} />
        {providerOptions.length > 0 ? (
          <Select label="Provider" value={form.providerName} onChange={(e) => pickProvider(e.target.value)} options={[{ value: '', label: 'Choose or type below' }, ...providerOptions.map((p) => ({ value: p.name, label: p.name }))]} />
        ) : <Input label="Provider" value={form.providerName} onChange={set('providerName')} placeholder={isStay ? 'Hotel or booking site' : 'Operator'} />}
        <Input label="Provider link" value={form.providerUrl} onChange={set('providerUrl')} placeholder="https://…" />
        <Input label={isStay ? 'Area / address' : 'From'} value={form.fromLocation} onChange={set('fromLocation')} />
        <Input label={isStay ? 'City' : 'To'} value={form.toLocation} onChange={set('toLocation')} />
        <Input label={isStay ? 'Check-in' : 'Departure'} type="datetime-local" value={form.startAt} onChange={set('startAt')} />
        <Input label={isStay ? 'Check-out' : 'Arrival'} type="datetime-local" value={form.endAt} min={form.startAt} onChange={set('endAt')} />
        <Input label="Travellers" type="number" min={1} max={100} value={form.travellerCount} onChange={set('travellerCount')} />
        <div className="form-grid" style={{ gridTemplateColumns: '2fr 1fr', gap: 8 }}>
          <Input label="Amount paid (optional)" type="number" min="0" step="0.01" value={form.amount} onChange={set('amount')} />
          <Select label="Currency" value={form.currency} onChange={set('currency')} options={CURRENCIES} />
        </div>
        <Textarea className="span-2" label="Notes" value={form.notes} onChange={set('notes')} rows={2} placeholder="Coach / seat, cancellation policy, contact number…" />
      </form>
    </Modal>
  );
}
