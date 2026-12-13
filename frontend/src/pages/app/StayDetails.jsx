import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ExternalLink, MapPin, BookmarkPlus } from 'lucide-react';
import { hotelApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { Alert, Badge, ErrorState, Loading } from '../../components/ui/primitives';
import WikiImage from '../../components/media/WikiImage';
import MapView from '../../components/maps/MapView';
import ReviewsSection from '../../components/trips/ReviewsSection';
import BookingFormModal from '../../components/booking/BookingFormModal';
import { money, titleCase } from '../../utils/format';
import { mapsDirections, placeLabel } from '../../utils/maps';

export default function StayDetails() {
  const { id } = useParams();
  const { data: h, loading, error, reload } = useAsync(() => hotelApi.get(id), [id]);
  const [saving, setSaving] = useState(false);
  if (loading && !h) return <Loading />;
  if (error) return <div className="container mt-3"><ErrorState error={error} onRetry={reload} /></div>;
  const band = h.priceBand;
  const label = placeLabel(h.name, h.area, h.destinationName);
  return (
    <div>
      <section className="guide-hero">
        <WikiImage title={h.userContributed ? null : h.name} name={h.name} category="City" eager />
        <div className="guide-hero-shade" />
        <div className="container guide-hero-inner">
          <Link to={`/app/stays?destinationId=${h.destinationId}`} className="back-link light">Stays in {h.destinationName}</Link>
          <div className="row-wrap mb-1"><Badge tone="glass">{titleCase(h.propertyType)}</Badge><Badge tone="glass">{titleCase(h.priceTier)}</Badge>{h.userContributed && <Badge tone="glass">Added by a traveller</Badge>}</div>
          <h1>{h.name}</h1>
          <p className="hero-lede"><MapPin size={16} /> {h.area ? `${h.area}, ` : ''}{h.destinationName}, {h.stateName}</p>
          <div className="row-wrap mt-2">
            <button className="btn btn-gold" onClick={() => setSaving(true)}><BookmarkPlus size={16} /> Save to a trip</button>
            {h.links?.website && <a className="btn btn-light" href={h.links.website} target="_blank" rel="noreferrer"><ExternalLink size={16} /> Property website</a>}
            <a className="btn btn-light" href={h.links.googleHotels} target="_blank" rel="noreferrer"><ExternalLink size={16} /> Check rates (Google)</a>
            <a className="btn btn-light" href={mapsDirections(label)} target="_blank" rel="noreferrer">Directions</a>
          </div>
        </div>
      </section>
      <div className="container grid grid-main-side guide-body">
        <div className="stack">
          <Alert tone="warning" title="TravelMate does not take reservations">{h.notice}</Alert>
          <div className="card">
            <h3>At a glance</h3>
            <dl className="kv">
              <dt>Type</dt><dd>{titleCase(h.propertyType)}</dd>
              <dt>Price</dt><dd>{band ? <>{money(band.min, band.currency)}{band.max ? ` – ${money(band.max, band.currency)}` : '+'} per night <span className="estimate">indicative</span><div className="xs faint">{band.label}</div></> : 'Check with the property'}</dd>
              {h.address && <><dt>Address</dt><dd>{h.address}</dd></>}
              <dt>Amenities</dt><dd>{h.amenities?.length ? h.amenities.join(', ') : <span className="faint">Not listed - check with the property</span>}</dd>
            </dl>
            {h.description && <p className="muted small mt-2">{h.description}</p>}
          </div>
          <ReviewsSection targetType="HOTEL" targetId={h.id} />
        </div>
        <aside className="stack sticky-side">
          {h.latitude != null ? <MapView height={300} points={[{ type: 'HOTEL', id: h.id, name: h.name, latitude: h.latitude, longitude: h.longitude, subtitle: 'Approximate location', directionsUrl: mapsDirections(label) }]} />
            : <Alert tone="info">No map pin for this stay. Use Directions to find it in Google Maps.</Alert>}
          <Link className="btn btn-block" to={`/app/destinations/${h.destinationId}`}>About {h.destinationName}</Link>
        </aside>
      </div>
      <BookingFormModal open={saving} onClose={() => setSaving(false)}
        preset={{ bookingType: 'HOTEL', status: 'PLANNED', hotelId: h.id, title: `Stay at ${h.name}`, providerName: h.name, providerUrl: h.website || '', fromLocation: h.area || '', toLocation: h.destinationName }} />
    </div>
  );
}
