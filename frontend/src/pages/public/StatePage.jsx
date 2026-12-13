import { useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowRight, Landmark, MapPin, Route, ExternalLink, Building2 } from 'lucide-react';
import { stateApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useFavourites } from '../../hooks/useFavourites';
import { useBase } from '../../hooks/useBase';
import { DestinationCard } from '../../components/trips/Cards';
import { ErrorState, Loading } from '../../components/ui/primitives';
import WikiImage from '../../components/media/WikiImage';
import MapView from '../../components/maps/MapView';

/** A dedicated travel guide for one state or union territory. */
export default function StatePage() {
  const { slug } = useParams();
  const base = useBase();
  const fav = useFavourites('DESTINATION');
  const { data, loading, error, reload } = useAsync(() => stateApi.get(slug), [slug]);
  const [category, setCategory] = useState('');
  const [district, setDistrict] = useState('');
  const dests = useMemo(() => (data?.destinations || [])
    .filter((d) => !category || d.category === category)
    .filter((d) => !district || d.district === district), [data, category, district]);

  if (loading && !data) return <Loading label="Opening the guide…" />;
  if (error) return <div className="container mt-3"><ErrorState error={error} onRetry={reload} /></div>;
  const s = data.state;
  const hero = data.destinations[0];
  const points = dests.map((d) => ({ type: 'DESTINATION', id: d.id, name: d.name, latitude: d.latitude, longitude: d.longitude,
    subtitle: d.category, link: `${base}/destinations/${d.slug}`, directionsUrl: d.mapLinks?.directions }));

  return (
    <div>
      <section className="guide-hero">
        <WikiImage title={hero?.wikipediaTitle || s.name} name={s.name} category={hero?.category} eager bare />
        <div className="guide-hero-shade" />
        <div className="container guide-hero-inner">
          <Link to={`${base}/states`} className="back-link light">All states &amp; UTs</Link>
          <div className="eyebrow" style={{ color: 'var(--sand)' }}>{s.regionType === 'STATE' ? 'State' : 'Union territory'} · {s.zone}</div>
          <h1>{s.name}</h1>
          <p className="hero-lede">{s.description}</p>
          <div className="guide-facts">
            {s.capital && <span><Building2 size={15} /> Capital: {s.capital}</span>}
            <span><MapPin size={15} /> {s.destinationCount} places in TravelMate</span>
            <span><Landmark size={15} /> {data.districts.filter((d) => d.destinationCount > 0).length} districts covered</span>
            {s.officialTourismWebsite && <a href={s.officialTourismWebsite} target="_blank" rel="noreferrer"><ExternalLink size={15} /> Official tourism site</a>}
          </div>
        </div>
      </section>

      {data.suggestedRoute.length > 1 && (
        <section className="container section-tight">
          <div className="route-strip">
            <div className="route-strip-head">
              <Route size={20} />
              <div><strong>Suggested route</strong><div className="xs muted">{data.routeNote}</div></div>
              {data.routeMapUrl && <a className="btn btn-sm btn-primary" href={data.routeMapUrl} target="_blank" rel="noreferrer">View route in Google Maps</a>}
            </div>
            <ol className="route-stops">
              {data.suggestedRoute.map((d, i) => (
                <li key={d.id}><Link to={`${base}/destinations/${d.slug}`}><span className="route-n">{i + 1}</span>{d.name}<span className="xs faint">{d.category}</span></Link></li>
              ))}
            </ol>
          </div>
        </section>
      )}

      <section className="container section-tight">
        <div className="between mb-2">
          <h2 style={{ margin: 0 }}>Places to explore</h2>
          <div className="row-wrap">
            <select className="input select" style={{ width: 'auto' }} value={district} onChange={(e) => setDistrict(e.target.value)} aria-label="Filter by district">
              <option value="">All districts</option>
              {data.districts.filter((d) => d.destinationCount > 0).map((d) => <option key={d.id} value={d.name}>{d.name} ({d.destinationCount})</option>)}
            </select>
          </div>
        </div>
        <div className="chip-row">
          <button className={`chip ${!category ? 'active' : ''}`} onClick={() => setCategory('')}>All</button>
          {data.categories.map((c) => <button key={c} className={`chip ${category === c ? 'active' : ''}`} onClick={() => setCategory(c === category ? '' : c)}>{c}</button>)}
        </div>
        <div className="grid grid-main-side">
          <div className="postcard-grid two">
            {dests.map((d) => <DestinationCard key={d.id} d={d} favourite={fav.ids.has(d.id)} onToggleFavourite={fav.toggle} />)}
          </div>
          <div className="sticky-side">
            <MapView height={460} points={points} />
            <p className="xs faint mt-1">Locations are approximate. Use each place's “Directions” link for navigation.</p>
            <Link to={`${base === '/app' ? '/app/discover' : '/explore'}?state=${s.slug}`} className="btn btn-block mt-2">Filter {s.name} by budget &amp; season <ArrowRight size={15} /></Link>
          </div>
        </div>
      </section>
    </div>
  );
}
