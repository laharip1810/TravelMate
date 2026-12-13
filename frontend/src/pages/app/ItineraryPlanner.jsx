import { useMemo, useState } from 'react';
import { useOutletContext } from 'react-router-dom';
import {
  AlertTriangle, ArrowDown, ArrowUp, CalendarDays, Check, Clock, GripVertical, LayoutGrid, List, Map as MapIcon, MapPin, Pencil, Plus, Trash2,
  Navigation, Route,
} from 'lucide-react';
import { activityApi, itineraryApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useToast } from '../../context/ToastContext';
import { Alert, Badge, Button, EmptyState, ErrorState, Loading, Tabs } from '../../components/ui/primitives';
import { Modal } from '../../components/ui/Modal';
import { Input, Select, Textarea } from '../../components/ui/Form';
import MapView, { MapLegend } from '../../components/maps/MapView';
import { CURRENCIES } from '../../utils/constants';
import { addDaysIso, date, money, time } from '../../utils/format';
import { mapsRoute, placeLabel } from '../../utils/maps';

const emptyItem = (day, currency) => ({ dayNumber: day, title: '', description: '', activityId: '', locationName: '', latitude: '', longitude: '', startTime: '', endTime: '', estimatedCost: '', currency, notes: '' });

/** Moves item `id` to position `index` of `toDay`, returning the new day->items map (pure, for DnD and buttons). */
export function moveItem(days, id, toDay, index) {
  const next = days.map((d) => ({ ...d, items: d.items.filter((i) => i.id !== id) }));
  const item = days.flatMap((d) => d.items).find((i) => i.id === id);
  if (!item) return days;
  const target = next.find((d) => d.dayNumber === toDay);
  const at = Math.max(0, Math.min(index, target.items.length));
  target.items.splice(at, 0, { ...item, dayNumber: toDay });
  return next;
}

export default function ItineraryPlanner() {
  const { trip, canEdit } = useOutletContext();
  const toast = useToast();
  const { data, loading, error, reload, setData } = useAsync(() => itineraryApi.get(trip.id), [trip.id]);
  const [view, setView] = useState('timeline');
  const [editing, setEditing] = useState(null);
  const [saving, setSaving] = useState(false);
  const [dragId, setDragId] = useState(null);
  const [overDay, setOverDay] = useState(null);
  const [lastWarning, setLastWarning] = useState(null);
  const acts = useAsync(() => (trip.destinationId ? activityApi.search({ destinationId: trip.destinationId, size: 50 }) : Promise.resolve({ content: [] })), [trip.destinationId]);

  const persistOrder = async (days, changedDays) => {
    const items = days.filter((d) => changedDays.includes(d.dayNumber))
      .flatMap((d) => d.items.map((i, idx) => ({ itemId: i.id, dayNumber: d.dayNumber, sortOrder: idx })));
    setData((prev) => ({ ...prev, days }));
    try {
      const updated = await itineraryApi.reorder(trip.id, items);
      setData(updated);
    } catch (e) { toast.error(e); reload(); }
  };

  const onDrop = (toDay, index) => {
    if (!dragId) return;
    const from = data.days.find((d) => d.items.some((i) => i.id === dragId)).dayNumber;
    const days = moveItem(data.days, dragId, toDay, index);
    setDragId(null);
    setOverDay(null);
    persistOrder(days, [...new Set([from, toDay])]);
  };

  const nudge = (item, dir) => {
    const day = data.days.find((d) => d.dayNumber === item.dayNumber);
    const idx = day.items.findIndex((i) => i.id === item.id);
    persistOrder(moveItem(data.days, item.id, item.dayNumber, idx + dir), [item.dayNumber]);
  };

  const save = async (e) => {
    e.preventDefault();
    setSaving(true);
    const body = Object.fromEntries(Object.entries(editing).filter(([k]) => k !== 'id').map(([k, v]) => [k, v === '' ? null : v]));
    body.dayNumber = Number(body.dayNumber);
    if (body.activityId) body.activityId = Number(body.activityId);
    try {
      const res = editing.id ? await itineraryApi.update(editing.id, body) : await itineraryApi.add(trip.id, body);
      if (res.warning) { setLastWarning(res.warning); toast.warning('Saved — but it overlaps with another activity'); } else toast.success('Itinerary updated');
      setEditing(null);
      reload();
    } catch (err) { toast.error(err); } finally { setSaving(false); }
  };

  const remove = async (item) => {
    try { await itineraryApi.remove(item.id); toast.success('Removed'); reload(); } catch (e) { toast.error(e); }
  };
  const toggleDone = async (item) => {
    try { await itineraryApi.complete(item.id, !item.completed); reload(); } catch (e) { toast.error(e); }
  };

  const points = useMemo(() => (data?.days || []).flatMap((d) => d.items.filter((i) => i.latitude != null).map((i) => ({
    type: 'ITINERARY', id: i.id, name: i.title, latitude: i.latitude, longitude: i.longitude,
    subtitle: `Day ${d.dayNumber}${i.startTime ? ` · ${time(i.startTime)}` : ''}`,
  }))), [data]);

  if (loading && !data) return <Loading />;
  if (error) return <ErrorState error={error} onRetry={reload} />;

  const pickActivity = (id) => {
    const a = acts.data?.content?.find((x) => String(x.id) === String(id));
    const loc = a ? (a.attractionId ? a.name.replace(/^Visit /, '') : a.destinationName) : null;
    setEditing((ed) => ({ ...ed, activityId: id, title: a ? a.name : ed.title, locationName: loc || ed.locationName, latitude: a?.latitude ?? ed.latitude, longitude: a?.longitude ?? ed.longitude, estimatedCost: a?.estimatedCost ?? ed.estimatedCost, currency: a?.currency || ed.currency }));
  };

  const renderItem = (i, idx, dayItems) => (
    <div key={i.id} className={`it-item ${dragId === i.id ? 'dragging' : ''} ${i.conflictsWith?.length ? 'conflict' : ''} ${i.completed ? 'done' : ''}`}
      draggable={canEdit} onDragStart={(e) => { setDragId(i.id); e.dataTransfer.effectAllowed = 'move'; }} onDragEnd={() => { setDragId(null); setOverDay(null); }}
      onDragOver={(e) => { if (dragId) { e.preventDefault(); e.stopPropagation(); setOverDay(i.dayNumber); } }}
      onDrop={(e) => { e.preventDefault(); e.stopPropagation(); onDrop(i.dayNumber, idx); }}>
      <div className="stack-sm" style={{ alignItems: 'center' }}>
        {canEdit && <GripVertical size={16} className="muted" aria-hidden />}
        {i.startTime ? <span className="it-time">{time(i.startTime)}</span> : <span className="xs muted">Any time</span>}
      </div>
      <div className="grow">
        <div className="it-title">{i.title}</div>
        <div className="xs muted row-wrap" style={{ gap: 8 }}>
          {i.startTime && <span><Clock size={11} /> {time(i.startTime)}–{time(i.endTime)}</span>}
          {i.locationName && <span><MapPin size={11} /> {i.locationName}</span>}
          {i.estimatedCost != null && <span>{Number(i.estimatedCost) === 0 ? 'Free' : money(i.estimatedCost, i.currency)}</span>}
        </div>
        {i.conflictsWith?.length > 0 && <div className="xs conflict-note"><AlertTriangle size={11} /> Overlaps with {i.conflictsWith.length} other activit{i.conflictsWith.length > 1 ? 'ies' : 'y'}</div>}
        {i.notes && <div className="xs muted mt-2">{i.notes}</div>}
      </div>
      {canEdit && (
        <div className="stack-sm">
          <div className="row" style={{ gap: 2 }}>
            <button className="btn btn-ghost btn-sm" onClick={() => toggleDone(i)} aria-label={i.completed ? 'Mark not done' : 'Mark done'} title="Done"><Check size={14} color={i.completed ? 'var(--teal-600)' : undefined} /></button>
            <button className="btn btn-ghost btn-sm" onClick={() => setEditing({ ...emptyItem(i.dayNumber, trip.currency), ...Object.fromEntries(Object.entries(i).map(([k, v]) => [k, v ?? ''])), startTime: time(i.startTime), endTime: time(i.endTime) })} aria-label="Edit"><Pencil size={14} /></button>
            <button className="btn btn-ghost btn-sm" onClick={() => remove(i)} aria-label="Delete"><Trash2 size={14} /></button>
          </div>
          <div className="row" style={{ gap: 2 }}>
            <button className="btn btn-ghost btn-sm" disabled={idx === 0} onClick={() => nudge(i, -1)} aria-label="Move up"><ArrowUp size={14} /></button>
            <button className="btn btn-ghost btn-sm" disabled={idx === dayItems.length - 1} onClick={() => nudge(i, 1)} aria-label="Move down"><ArrowDown size={14} /></button>
          </div>
        </div>
      )}
    </div>
  );

  // Calendar grid: Monday-first weeks spanning the trip
  const calendar = (() => {
    const start = new Date(trip.startDate + 'T00:00:00');
    const lead = (start.getDay() + 6) % 7;
    const cells = [];
    for (let i = 0; i < lead; i++) cells.push(null);
    data.days.forEach((d) => cells.push(d));
    while (cells.length % 7) cells.push(null);
    return cells;
  })();

  return (
    <div className="stack">
      <div className="between">
        <Tabs value={view} onChange={setView} tabs={[
          { value: 'timeline', label: 'Timeline', icon: List }, { value: 'board', label: 'Planner', icon: LayoutGrid },
          { value: 'calendar', label: 'Calendar', icon: CalendarDays }, { value: 'map', label: 'Map', icon: MapIcon },
        ]} />
        {canEdit && <Button variant="primary" icon={Plus} onClick={() => setEditing(emptyItem(1, trip.currency))}>Add activity</Button>}
      </div>
      {data.conflictCount > 0 && <Alert tone="warning" title={`${data.conflictCount} schedule conflict${data.conflictCount > 1 ? 's' : ''}`}>Some activities overlap in time. Adjacent activities (one ends when the next starts) are fine.</Alert>}
      {lastWarning && <Alert tone="warning">{lastWarning}</Alert>}
      {!canEdit && <Alert tone="info">You're a viewer on this trip — you can see the plan and leave comments, but not edit it.</Alert>}

      {view === 'board' && (
        <div className="board">
          {data.days.map((d) => (
            <div key={d.dayNumber} className="day-col">
              <div className="day-head">
                <div><div className="day-num">Day {d.dayNumber}</div><div className="xs muted">{date(d.date, { weekday: 'long', day: 'numeric', month: 'short' })}</div></div>
                <div className="row">{d.hasConflicts && <Badge tone="terra">Conflict</Badge>}<Badge tone="teal">{money(d.estimatedTotal, data.currency)}</Badge>
                  {canEdit && <button className="btn btn-ghost btn-sm" onClick={() => setEditing(emptyItem(d.dayNumber, trip.currency))} aria-label={`Add to day ${d.dayNumber}`}><Plus size={14} /></button>}
                </div>
              </div>
              <div className={`day-body ${overDay === d.dayNumber ? 'drag-over' : ''}`}
                onDragOver={(e) => { if (dragId) { e.preventDefault(); setOverDay(d.dayNumber); } }}
                onDragLeave={() => setOverDay(null)}
                onDrop={(e) => { e.preventDefault(); onDrop(d.dayNumber, d.items.length); }}>
                {d.items.length ? d.items.map((i, idx) => renderItem(i, idx, d.items)) : <div className="xs muted center" style={{ padding: 16 }}>{canEdit ? 'Drop activities here or click +' : 'Free day'}</div>}
              </div>
            </div>
          ))}
        </div>
      )}

      {view === 'timeline' && (
        <div className="day-timeline">
          {data.days.map((d) => {
            const stops = d.items.filter((i) => i.locationName).map((i) => placeLabel(i.locationName, trip.destinationName));
            const route = stops.length > 1 ? mapsRoute(stops) : null;
            return (
              <section key={d.dayNumber} className={`dt-day ${d.hasConflicts ? 'has-conflict' : ''}`}>
                <header className="dt-head">
                  <div className="dt-badge"><span>Day</span><strong>{d.dayNumber}</strong></div>
                  <div className="grow">
                    <h3>{date(d.date, { weekday: 'long', day: 'numeric', month: 'long' })}</h3>
                    <div className="xs faint">{d.items.length} stop{d.items.length === 1 ? '' : 's'} · est. {money(d.estimatedTotal, data.currency)}{d.hasConflicts ? ' · has overlaps' : ''}</div>
                  </div>
                  <div className="row-wrap">
                    {route && <a className="btn btn-sm" href={route} target="_blank" rel="noreferrer"><Route size={14} /> Day route</a>}
                    {canEdit && <button className="btn btn-sm btn-ghost" onClick={() => setEditing(emptyItem(d.dayNumber, trip.currency))}><Plus size={14} /> Add</button>}
                  </div>
                </header>
                <ol className="dt-items">
                  {d.items.length ? d.items.map((i, idx) => (
                    <li key={i.id} className={`dt-item ${i.completed ? 'done' : ''} ${i.conflictsWith?.length ? 'conflict' : ''}`} style={{ animationDelay: `${idx * 70}ms` }}>
                      <div className="dt-time">{i.startTime ? <><strong>{time(i.startTime)}</strong><span>{time(i.endTime)}</span></> : <span className="faint">Any time</span>}</div>
                      <div className="dt-dot">{i.completed ? <Check size={12} /> : idx + 1}</div>
                      <div className="dt-card">
                        <div className="between" style={{ alignItems: 'flex-start' }}>
                          <div className="grow">
                            <strong>{i.title}</strong>
                            <div className="xs faint row-wrap" style={{ gap: 10 }}>
                              {i.locationName && <span><MapPin size={11} /> {i.locationName}</span>}
                              {i.estimatedCost != null && <span>{Number(i.estimatedCost) === 0 ? 'Free' : `${money(i.estimatedCost, i.currency)} est.`}</span>}
                            </div>
                            {i.conflictsWith?.length > 0 && <div className="xs conflict-note"><AlertTriangle size={11} /> Overlaps with another stop</div>}
                            {i.notes && <div className="xs muted mt-1">{i.notes}</div>}
                          </div>
                          <div className="row" style={{ gap: 2 }}>
                            {i.directionsUrl && <a className="btn btn-ghost btn-sm" href={i.directionsUrl} target="_blank" rel="noreferrer" aria-label={`Directions to ${i.title}`}><Navigation size={14} /></a>}
                            {canEdit && <button className="btn btn-ghost btn-sm" onClick={() => toggleDone(i)} aria-label={i.completed ? 'Mark not done' : 'Mark done'}><Check size={14} color={i.completed ? 'var(--teal-600)' : undefined} /></button>}
                            {canEdit && <button className="btn btn-ghost btn-sm" onClick={() => setEditing({ ...emptyItem(i.dayNumber, trip.currency), ...Object.fromEntries(Object.entries(i).map(([k, v]) => [k, v ?? ''])), startTime: time(i.startTime), endTime: time(i.endTime) })} aria-label="Edit"><Pencil size={14} /></button>}
                          </div>
                        </div>
                      </div>
                    </li>
                  )) : <li className="dt-empty">{canEdit ? 'A free day - add a stop, or drag one here in the Planner view.' : 'Free day'}</li>}
                </ol>
              </section>
            );
          })}
        </div>
      )}

      {view === 'calendar' && (
        <div className="card">
          <div className="calendar">
            {['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'].map((d) => <div key={d} className="cal-head">{d}</div>)}
            {calendar.map((d, idx) => d ? (
              <div key={idx} className="cal-cell trip-day">
                <span className="d">{date(d.date, { day: 'numeric', month: 'short' })} · Day {d.dayNumber}</span>
                {d.items.slice(0, 4).map((i) => <span key={i.id} className="cal-event" title={i.title}>{i.startTime ? `${time(i.startTime)} ` : ''}{i.title}</span>)}
                {d.items.length > 4 && <span className="xs muted">+{d.items.length - 4} more</span>}
              </div>
            ) : <div key={idx} className="cal-cell outside" />)}
          </div>
        </div>
      )}

      {view === 'map' && (
        <div className="card">
          <div className="card-title"><h3>Itinerary map</h3><MapLegend types={['ITINERARY']} /></div>
          {points.length ? <MapView points={points} connectOrder height={480} /> : <EmptyState icon={MapIcon} title="No locations yet">Add activities with locations to see them on the map.</EmptyState>}
          <p className="xs muted mt-2">Numbered pins follow your itinerary order. Dashed lines show visiting order only — they are not road routes.</p>
        </div>
      )}

      <Modal open={!!editing} onClose={() => setEditing(null)} title={editing?.id ? 'Edit activity' : 'Add activity'} size="lg"
        footer={<><Button onClick={() => setEditing(null)}>Cancel</Button><Button variant="primary" loading={saving} onClick={save}>Save</Button></>}>
        {editing && (
          <form className="form-grid" onSubmit={save}>
            <Select label="Day" value={editing.dayNumber} onChange={(e) => setEditing({ ...editing, dayNumber: e.target.value })}
              options={data.days.map((d) => ({ value: d.dayNumber, label: `Day ${d.dayNumber} · ${date(addDaysIso(trip.startDate, d.dayNumber - 1), { day: 'numeric', month: 'short' })}` }))} />
            <Select label="From activity catalogue (optional)" value={editing.activityId} onChange={(e) => pickActivity(e.target.value)}
              options={[{ value: '', label: 'Custom activity' }, ...(acts.data?.content || []).map((a) => ({ value: a.id, label: a.name }))]} />
            <Input className="full" label="Title" required value={editing.title} onChange={(e) => setEditing({ ...editing, title: e.target.value })} />
            <Input label="Start time" type="time" value={editing.startTime} onChange={(e) => setEditing({ ...editing, startTime: e.target.value })} />
            <Input label="End time" type="time" value={editing.endTime} onChange={(e) => setEditing({ ...editing, endTime: e.target.value })} hint="Leave empty with a catalogue activity to use its duration" />
            <Input className="full" label="Location" value={editing.locationName} onChange={(e) => setEditing({ ...editing, locationName: e.target.value })} />
            <Input label="Latitude" type="number" step="any" value={editing.latitude} onChange={(e) => setEditing({ ...editing, latitude: e.target.value })} />
            <Input label="Longitude" type="number" step="any" value={editing.longitude} onChange={(e) => setEditing({ ...editing, longitude: e.target.value })} />
            <Input label="Estimated cost" type="number" min="0" step="0.01" value={editing.estimatedCost} onChange={(e) => setEditing({ ...editing, estimatedCost: e.target.value })} />
            <Select label="Currency" value={editing.currency} onChange={(e) => setEditing({ ...editing, currency: e.target.value })} options={CURRENCIES} />
            <Textarea className="full" label="Notes" value={editing.notes} onChange={(e) => setEditing({ ...editing, notes: e.target.value })} rows={2} />
          </form>
        )}
      </Modal>
    </div>
  );
}
