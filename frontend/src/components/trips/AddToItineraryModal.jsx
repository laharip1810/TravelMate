import { useEffect, useState } from 'react';
import { CalendarPlus } from 'lucide-react';
import { itineraryApi, tripApi } from '../../api';
import { Modal } from '../ui/Modal';
import { Alert, Button } from '../ui/primitives';
import { Input, Select } from '../ui/Form';
import { useToast } from '../../context/ToastContext';
import { addDaysIso, date, hours } from '../../utils/format';

const endTime = (start, h) => {
  const [hh, mm] = start.split(':').map(Number);
  const total = Math.min(23 * 60 + 59, hh * 60 + mm + Math.round(Number(h) * 60));
  return `${String(Math.floor(total / 60)).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;
};

/**
 * Adds an activity - or a named place such as an attraction (isPlace) - into a trip's itinerary.
 * The end time is derived from the duration.
 */
export default function AddToItineraryModal({ activity, tripId: fixedTrip, onClose, onAdded }) {
  const toast = useToast();
  const [trips, setTrips] = useState([]);
  const [tripId, setTripId] = useState(fixedTrip || '');
  const [day, setDay] = useState(1);
  const [start, setStart] = useState('10:00');
  const [saving, setSaving] = useState(false);
  const [warning, setWarning] = useState(null);

  useEffect(() => {
    tripApi.list().then((list) => {
      const editable = list.filter((t) => t.myRole !== 'VIEWER' && t.status !== 'CANCELLED' && t.status !== 'COMPLETED');
      setTrips(editable);
      if (!fixedTrip && editable.length) setTripId(String(editable[0].id));
    }).catch(() => {});
  }, [fixedTrip]);

  const trip = trips.find((t) => String(t.id) === String(tripId));
  const days = trip ? Array.from({ length: trip.durationDays }, (_, i) => ({ value: i + 1, label: `Day ${i + 1} · ${date(addDaysIso(trip.startDate, i), { weekday: 'short', day: 'numeric', month: 'short' })}` })) : [];

  const add = async () => {
    setSaving(true);
    try {
      const body = activity.isPlace
        ? {
          dayNumber: Number(day), title: activity.name, locationName: activity.locationName || activity.name,
          latitude: activity.latitude ?? null, longitude: activity.longitude ?? null, startTime: start || null,
          endTime: start ? endTime(start, activity.durationHours || 2) : null, description: activity.description || null,
        }
        : { dayNumber: Number(day), activityId: activity.id, startTime: start || null };
      const res = await itineraryApi.add(tripId, body);
      if (res.warning) { setWarning(res.warning); toast.warning('Added, but it overlaps with another activity'); }
      else { toast.success(`Added to day ${day}`); onClose(); }
      onAdded?.(res);
    } catch (e) { toast.error(e); } finally { setSaving(false); }
  };

  return (
    <Modal open={!!activity} onClose={onClose} title="Add to itinerary"
      footer={<><Button onClick={onClose}>{warning ? 'Done' : 'Cancel'}</Button>{!warning && <Button variant="primary" icon={CalendarPlus} loading={saving} disabled={!tripId} onClick={add}>Add activity</Button>}</>}>
      {activity && (
        <div className="stack">
          <div><strong>{activity.name}</strong><div className="xs muted">{activity.destinationName}{activity.durationHours ? ` · ${hours(activity.durationHours)}` : ''}</div></div>
          {warning && <Alert tone="warning" title="Schedule conflict">{warning} You can reorder or edit it in the itinerary planner.</Alert>}
          {!fixedTrip && (trips.length ? (
            <Select label="Trip" value={tripId} onChange={(e) => { setTripId(e.target.value); setDay(1); }} options={trips.map((t) => ({ value: t.id, label: `${t.name} (${t.destinationName})` }))} />
          ) : <Alert tone="info">Create a trip first to add activities to an itinerary.</Alert>)}
          {trip && (
            <div className="form-grid">
              <Select label="Day" value={day} onChange={(e) => setDay(e.target.value)} options={days} />
              <Input label="Start time" type="time" value={start} onChange={(e) => setStart(e.target.value)} hint="End time is calculated from the duration" />
            </div>
          )}
        </div>
      )}
    </Modal>
  );
}
