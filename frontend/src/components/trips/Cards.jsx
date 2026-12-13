import { Link } from 'react-router-dom';
import { useBase } from '../../hooks/useBase';
import { Heart, Clock, CalendarDays, Wallet, Users, MapPin, Star, CalendarPlus, Navigation, BedDouble } from 'lucide-react';
import WikiImage from '../media/WikiImage';
import { StatusBadge } from '../ui/primitives';
import { dateRange, hours, money, titleCase, daysUntil } from '../../utils/format';

/** Destination postcard: real photo (Wikimedia) or illustrated fallback, state eyebrow, estimate label. */
export function DestinationCard({ d, favourite, onToggleFavourite, wide, distanceKm }) {
  const base = useBase();
  return (
    <Link to={`${base}/destinations/${d.slug}`} className={`postcard ${wide ? 'wide' : ''}`} aria-label={`${d.name}, ${d.stateName}`}>
      <WikiImage title={d.wikipediaTitle} src={d.mainImageUrl} name={d.name} category={d.category} bare />
      <div className="pc-top">
        <span className="badge badge-glass">{d.category}</span>
        {onToggleFavourite && (
          <button type="button" className={`fav-btn ${favourite ? 'on' : ''}`} aria-label={favourite ? 'Remove from saved places' : 'Save place'}
            onClick={(e) => { e.preventDefault(); e.stopPropagation(); onToggleFavourite(d); }}>
            <Heart />
          </button>
        )}
      </div>
      <div className="pc-body">
        <div className="pc-state">{d.district ? `${d.district} · ` : ''}{d.stateName}</div>
        <h3>{d.name}</h3>
        <div className="pc-meta">
          {d.bestSeason && <span><CalendarDays /> {d.bestSeason}</span>}
          {d.recommendedDurationDays && <span><Clock /> {d.recommendedDurationDays}d</span>}
          <span title="TravelMate estimate per person per day"><Wallet /> ~{money(d.estimatedDailyBudget, d.currency, { compact: true })}/day</span>
          {distanceKm !== undefined && <span><MapPin /> {Math.round(distanceKm)} km</span>}
        </div>
      </div>
    </Link>
  );
}

/** State / union territory tile for the India grid. */
export function StateCard({ s }) {
  const base = useBase();
  return (
    <Link to={`${base}/states/${s.slug}`} className="state-tile">
      <WikiImage title={s.wikipediaTitle || s.name} src={s.heroImageUrl} name={s.name} credit={false} bare />
      <div className="state-tile-body">
        <span className="xs">{s.regionType === 'UNION_TERRITORY' ? 'Union territory' : 'State'} · {s.zone}</span>
        <strong>{s.name}</strong>
        <span className="xs">{s.destinationCount} places</span>
      </div>
    </Link>
  );
}

export function ActivityCard({ a, reasons, score, onAdd, onFavourite, favourite }) {
  return (
    <div className="list-card">
      <WikiImage title={a.imageTitle} name={a.destinationName} category={null} credit={false} />
      <div className="stack-sm" style={{ minWidth: 0 }}>
        <div className="between" style={{ alignItems: 'flex-start' }}>
          <div className="grow">
            <div className="xs faint">{a.destinationName}{a.stateName ? ` · ${a.stateName}` : ''}</div>
            <h4>{a.name}</h4>
          </div>
          {score !== undefined && <span className="badge badge-gold">{score}% match</span>}
        </div>
        <div className="row-wrap small muted">
          <span className="badge">{titleCase(a.category)}</span>
          <span><Clock size={13} /> {hours(a.durationHours)}</span>
          {a.estimatedCost != null
            ? <span>{money(a.estimatedCost, a.currency)} <span className="estimate">est.</span></span>
            : <span className="faint">Cost: check locally</span>}
          {a.reviewCount > 0 && <span><Star size={13} /> {Number(a.rating).toFixed(1)}</span>}
        </div>
        {reasons?.length > 0 && <div className="xs muted">{reasons.slice(0, 3).join(' · ')}</div>}
        <div className="row-wrap">
          {onAdd && <button className="btn btn-sm btn-primary" onClick={() => onAdd(a)}><CalendarPlus /> Add to itinerary</button>}
          {a.mapLinks?.directions && <a className="btn btn-sm" href={a.mapLinks.directions} target="_blank" rel="noreferrer"><Navigation /> Directions</a>}
          {onFavourite && <button className={`btn btn-sm ${favourite ? 'btn-danger' : ''}`} onClick={() => onFavourite(a)}><Heart /> {favourite ? 'Saved' : 'Save'}</button>}
        </div>
      </div>
    </div>
  );
}

const TIER_LABEL = { BUDGET: '₹', MID_RANGE: '₹₹', PREMIUM: '₹₹₹', LUXURY: '₹₹₹₹' };

export function HotelCard({ h, onSave }) {
  const band = h.priceBand;
  return (
    <div className="list-card">
      <WikiImage title={h.userContributed ? null : h.name} name={titleCase(h.propertyType)} category="City" credit={false} />
      <div className="stack-sm" style={{ minWidth: 0 }}>
        <div className="between" style={{ alignItems: 'flex-start' }}>
          <div className="grow">
            <div className="xs faint">{h.area ? `${h.area} · ` : ''}{h.destinationName}, {h.stateName}</div>
            <Link to={`/app/stays/${h.id}`}><h4>{h.name}</h4></Link>
          </div>
          <span className="badge badge-gold" title="Price tier">{TIER_LABEL[h.priceTier]}</span>
        </div>
        <div className="row-wrap small muted">
          <span className="badge">{titleCase(h.propertyType)}</span>
          {band && <span>{money(band.min, band.currency, { compact: true })}{band.max ? `–${money(band.max, band.currency, { compact: true })}` : '+'} / night <span className="estimate">indicative</span></span>}
          {h.userContributed && <span className="badge badge-teal">Added by a traveller</span>}
        </div>
        <div className="row-wrap">
          <Link className="btn btn-sm" to={`/app/stays/${h.id}`}><BedDouble /> Details</Link>
          {onSave && <button className="btn btn-sm btn-primary" onClick={() => onSave(h)}>Save to a trip</button>}
          {h.links?.googleMaps && <a className="btn btn-sm btn-ghost" href={h.links.googleMaps} target="_blank" rel="noreferrer"><MapPin /> Map</a>}
        </div>
      </div>
    </div>
  );
}

/** Trip "boarding pass" card used on the My Trips page and dashboard. */
export function TripCard({ t }) {
  const until = daysUntil(t.startDate);
  const spentPct = t.totalBudget > 0 ? Math.min(100, Math.round((t.totalSpent / t.totalBudget) * 100)) : 0;
  return (
    <Link to={`/app/trips/${t.id}`} className="trip-pass">
      <WikiImage title={t.wikipediaTitle} src={t.coverImage} name={t.destinationName} className="trip-pass-img" credit={false} />
      <div className="trip-pass-body">
        <div className="between">
          <StatusBadge status={t.status} />
          {t.status === 'UPCOMING' || t.status === 'PLANNING' ? (until >= 0 && <span className="xs faint">in {until} day{until === 1 ? '' : 's'}</span>) : null}
        </div>
        <h3>{t.name}</h3>
        <div className="small muted"><MapPin size={13} /> {t.destinationName}{t.stateName ? `, ${t.stateName}` : ''}</div>
        <div className="trip-pass-stub">
          <div><span className="xs faint">Dates</span><strong>{dateRange(t.startDate, t.endDate)}</strong></div>
          <div><span className="xs faint">Travellers</span><strong><Users size={13} /> {t.travellerCount}</strong></div>
          <div><span className="xs faint">Budget used</span><strong>{spentPct}%</strong></div>
        </div>
      </div>
    </Link>
  );
}
