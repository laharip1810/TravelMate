import { Navigation, Map as MapIcon, Compass, Route } from 'lucide-react';

/** Hand-off buttons to Google Maps (no API key needed). Links come from the backend or utils/maps. */
export default function MapLinks({ links, routeUrl, dark, compact }) {
  if (!links && !routeUrl) return null;
  return (
    <div className={`maplinks ${dark ? 'on-dark' : ''}`}>
      {links?.directions && <a href={links.directions} target="_blank" rel="noreferrer"><Navigation /> {compact ? 'Directions' : 'Get directions'}</a>}
      {links?.openInMaps && <a href={links.openInMaps} target="_blank" rel="noreferrer"><MapIcon /> {compact ? 'Map' : 'Open in Google Maps'}</a>}
      {links?.exploreNearby && !compact && <a href={links.exploreNearby} target="_blank" rel="noreferrer"><Compass /> Explore nearby</a>}
      {routeUrl && <a href={routeUrl} target="_blank" rel="noreferrer"><Route /> View route</a>}
    </div>
  );
}
