/** Google Maps URLs (Maps URLs API) - open Google Maps without any API key. */
const BASE = 'https://www.google.com/maps';
const enc = encodeURIComponent;

export const mapsSearch = (query) => `${BASE}/search/?api=1&query=${enc(query)}`;
export const mapsDirections = (destination, origin, travelmode) =>
  `${BASE}/dir/?api=1${origin ? `&origin=${enc(origin)}` : ''}&destination=${enc(destination)}${travelmode ? `&travelmode=${travelmode}` : ''}`;
export const mapsNearby = (what, place) => mapsSearch(`${what} near ${place}`);
export const mapsAt = (lat, lng) => `${BASE}/search/?api=1&query=${lat},${lng}`;

/** Multi-stop route; Google Maps URLs accept a limited number of waypoints. */
export function mapsRoute(stops, max = 8) {
  const s = stops.filter(Boolean);
  if (s.length === 0) return null;
  if (s.length === 1) return mapsDirections(s[0]);
  const mid = s.slice(1, -1).slice(0, max);
  return `${BASE}/dir/?api=1&origin=${enc(s[0])}&destination=${enc(s[s.length - 1])}${mid.length ? `&waypoints=${mid.map(enc).join('%7C')}` : ''}`;
}

export const placeLabel = (...parts) => {
  const p = parts.filter(Boolean);
  const label = p.join(', ');
  return /india$/i.test(label) ? label : `${label}, India`;
};
