import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { CalendarDays, Clock, Heart, MapPin, Wallet, CalendarPlus, Info, BookOpen, Compass, BedDouble, TrainFront, Navigation, ExternalLink } from 'lucide-react';
import { activityApi, destinationApi, miscApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useFavourites } from '../../hooks/useFavourites';
import { useBase } from '../../hooks/useBase';
import { useAuth } from '../../context/AuthContext';
import { Alert, Badge, ErrorState, Loading } from '../../components/ui/primitives';
import WikiImage from '../../components/media/WikiImage';
import MapLinks from '../../components/media/MapLinks';
import { ActivityCard, DestinationCard, HotelCard } from '../../components/trips/Cards';
import MapView, { MapLegend } from '../../components/maps/MapView';
import ReviewsSection from '../../components/trips/ReviewsSection';
import AddToItineraryModal from '../../components/trips/AddToItineraryModal';
import { money, titleCase } from '../../utils/format';
import { mapsNearby, mapsSearch } from '../../utils/maps';
import { pushRecent } from '../../utils/recent';

/** Destination page laid out like a travel guide. */
export default function DestinationDetails() {
  const { slug } = useParams();
  const base = useBase();
  const navigate = useNavigate();
  const { isAuthenticated } = useAuth();
  const fav = useFavourites('DESTINATION');
  const { data, loading, error, reload } = useAsync(() => destinationApi.get(slug), [slug]);
  const [activities, setActivities] = useState([]);
  const [hotels, setHotels] = useState([]);
  const [points, setPoints] = useState([]);
  const [adding, setAdding] = useState(null);

  const d = data?.destination;
  useEffect(() => {
    if (!d) return;
    pushRecent(d);
    activityApi.search({ destinationId: d.id, size: 40 }).then((r) => setActivities(r.content)).catch(() => {});
    destinationApi.hotels(d.id).then(setHotels).catch(() => {});
    miscApi.points({ destinationId: d.id }).then(setPoints).catch(() => {});
  }, [d?.id]); // eslint-disable-line

  if (loading && !data) return <Loading label="Opening the guide…" />;
  if (error) return <div className="container mt-3"><ErrorState error={error} onRetry={reload} /></div>;

  const requireLogin = (fn) => (...args) => (isAuthenticated ? fn(...args) : navigate('/login', { state: { from: `/app/destinations/${d.slug}` } }));
  const experiences = activities.filter((a) => !a.attractionId);
  const place = `${d.name}, ${d.stateName}, India`;

  return (
    <article>
      <section className="guide-hero tall">
        <WikiImage title={d.wikipediaTitle} src={d.mainImageUrl} name={d.name} category={d.category} eager bare />
        <div className="guide-hero-shade" />
        <div className="container guide-hero-inner">
          <Link to={`${base}/states/${d.stateSlug}`} className="back-link light">{d.stateName}</Link>
          <div className="row-wrap mb-1">
            <Badge tone="glass">{d.category}</Badge>
            {d.district && <Badge tone="glass">{d.district} district</Badge>}
          </div>
          <h1>{d.name}</h1>
          <p className="hero-lede">{d.description}</p>
          <div className="row-wrap mt-2">
            <button className="btn btn-gold" onClick={requireLogin(() => navigate(`/app/trips/new?destinationId=${d.id}`))}><CalendarPlus size={16} /> Plan a trip here</button>
            <button className={`btn btn-light ${fav.ids.has(d.id) ? 'on' : ''}`} onClick={() => fav.toggle(d)}><Heart size={16} fill={fav.ids.has(d.id) ? 'currentColor' : 'none'} /> {fav.ids.has(d.id) ? 'Saved' : 'Save'}</button>
            <MapLinks links={d.mapLinks} dark />
          </div>
        </div>
      </section>

      <div className="container">
        <div className="fact-band">
          <div><CalendarDays /><span>Best season</span><strong>{d.bestSeason || 'Varies'}</strong></div>
          <div><Clock /><span>Suggested stay</span><strong>{d.recommendedDurationDays ? `${d.recommendedDurationDays} day${d.recommendedDurationDays > 1 ? 's' : ''}` : 'Flexible'}</strong></div>
          <div><Wallet /><span>Daily budget <em className="estimate">estimate</em></span><strong>~{money(d.estimatedDailyBudget, d.currency)} / person</strong></div>
          <div><MapPin /><span>Nearest town</span><strong>{d.nearestTown || d.district || d.stateName}</strong></div>
        </div>

        <div className="grid grid-main-side guide-body">
          <div className="stack guide-main">
            {data.attractions.length > 0 && (
              <section>
                <div className="section-label"><Compass size={18} /> Things to see</div>
                <ol className="attraction-list">
                  {data.attractions.map((a, i) => (
                    <li key={a.id}>
                      <span className="attr-n">{String(i + 1).padStart(2, '0')}</span>
                      <div className="grow">
                        <strong>{a.name}</strong>
                        <div className="xs faint">{titleCase(a.category)}{a.openingHours ? ` · ${a.openingHours}` : ''}{a.entryFee ? ` · ${a.entryFee}` : ''}</div>
                      </div>
                      <div className="row-wrap attr-actions">
                        <a className="btn btn-sm btn-ghost" href={a.mapLinks.directions} target="_blank" rel="noreferrer" aria-label={`Directions to ${a.name}`}><Navigation size={14} /> Directions</a>
                        <button className="btn btn-sm" onClick={requireLogin(() => setAdding({ isPlace: true, id: a.id, name: a.name, locationName: a.name, destinationName: d.name, latitude: a.latitude, longitude: a.longitude, durationHours: 2 }))}><CalendarPlus size={14} /> Add</button>
                      </div>
                    </li>
                  ))}
                </ol>
                <p className="xs faint">Opening hours and entry fees are not listed unless verified. Check them on the official site or locally before you go.</p>
              </section>
            )}

            {experiences.length > 0 && (
              <section>
                <div className="section-label"><BookOpen size={18} /> Signature experiences</div>
                <div className="stack-sm">
                  {experiences.map((a) => <ActivityCard key={a.id} a={a} onAdd={requireLogin(setAdding)} />)}
                </div>
              </section>
            )}

            <section>
              <div className="section-label"><BedDouble size={18} /> Where to stay</div>
              {hotels.length > 0 ? (
                <div className="stack-sm">{hotels.map((h) => <HotelCard key={h.id} h={h} />)}</div>
              ) : <p className="muted small">No stays listed for {d.name} yet.</p>}
              <div className="row-wrap mt-1">
                <a className="btn btn-sm" href={mapsSearch(`hotels in ${place}`)} target="_blank" rel="noreferrer"><ExternalLink size={14} /> Hotels near {d.name} on Google Maps</a>
                <a className="btn btn-sm btn-ghost" href={mapsNearby('homestays', place)} target="_blank" rel="noreferrer">Homestays</a>
                {isAuthenticated && <Link className="btn btn-sm btn-ghost" to={`/app/stays?destinationId=${d.id}`}>Add a stay you found</Link>}
              </div>
            </section>

            <section>
              <div className="section-label"><TrainFront size={18} /> Getting there</div>
              <p className="small muted">Plan trains, buses and flights to {d.nearestTown || d.name} on the providers' own sites - TravelMate builds the search links and keeps your booking records.</p>
              <Link className="btn btn-sm" to={`/app/transport?to=${encodeURIComponent(d.nearestTown || d.name)}`}>Open the transport planner</Link>
            </section>

            <section>
              <div className="section-label"><Info size={18} /> Good to know</div>
              {data.travelTips && <p>{data.travelTips}</p>}
              <Alert tone="warning" title="About this information">
                {data.dataNotice}{' '}
                {data.sourceUrl && <>Background reading: <a href={data.sourceUrl} target="_blank" rel="noreferrer">Wikipedia</a>.</>}
                {data.officialWebsite && <> Official website: <a href={data.officialWebsite} target="_blank" rel="noreferrer">{data.officialWebsite}</a>.</>}
              </Alert>
            </section>

            <ReviewsSection targetType="DESTINATION" targetId={d.id} />
          </div>

          <aside className="stack sticky-side">
            <MapView height={340} points={points} />
            <MapLegend types={['DESTINATION', 'ATTRACTION', 'HOTEL']} />
            <p className="xs faint">{d.coordinatesApproximate ? 'The marker shows an approximate location. ' : ''}Most attractions open in Google Maps by name.</p>
            {data.nearby.length > 0 && (
              <div>
                <div className="section-label">Nearby</div>
                <div className="stack-sm">
                  {data.nearby.slice(0, 4).map((n) => <DestinationCard key={n.destination.id} d={n.destination} wide distanceKm={n.distanceKm} />)}
                </div>
                <p className="xs faint mt-1">Straight-line distances, not road distances.</p>
              </div>
            )}
          </aside>
        </div>
      </div>
      {adding && <AddToItineraryModal activity={adding} onClose={() => setAdding(null)} />}
    </article>
  );
}
