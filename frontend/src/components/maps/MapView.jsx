import { useEffect, useMemo } from 'react';
import { MapContainer, Marker, Polyline, Popup, TileLayer, useMap } from 'react-leaflet';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { Link } from 'react-router-dom';
import { useConfig } from '../../context/ConfigContext';

export const TYPE_STYLE = {
  DESTINATION: { color: '#0e1a2b', label: '•', name: 'Destination' },
  ATTRACTION: { color: '#4e8b8a', label: 'A', name: 'Attraction' },
  ACTIVITY: { color: '#4e8b8a', label: 'A', name: 'Activity' },
  HOTEL: { color: '#c29b4a', label: 'H', name: 'Stay' },
  ITINERARY: { color: '#1f4d3a', label: '', name: 'Itinerary stop' },
  ME: { color: '#b65a3c', label: '★', name: 'Selected point' },
};

const iconCache = {};
function pinIcon(type, text) {
  const key = `${type}-${text}`;
  if (!iconCache[key]) {
    const s = TYPE_STYLE[type] || TYPE_STYLE.ACTIVITY;
    iconCache[key] = L.divIcon({
      className: '',
      html: `<div class="tm-pin" style="background:${s.color}"><span>${text ?? s.label}</span></div>`,
      iconSize: [30, 30],
      iconAnchor: [15, 30],
      popupAnchor: [0, -28],
    });
  }
  return iconCache[key];
}

function FitBounds({ positions }) {
  const map = useMap();
  useEffect(() => {
    if (!positions.length) return;
    if (positions.length === 1) map.setView(positions[0], 11);
    else map.fitBounds(L.latLngBounds(positions), { padding: [40, 40], maxZoom: 14 });
  }, [map, positions]);
  return null;
}

/**
 * OpenStreetMap + Leaflet map. Works without any paid subscription.
 * `connectOrder` draws dashed straight connectors between consecutive itinerary stops (clearly NOT road
 * routes); real navigation is handed off to Google Maps through the "Directions" links.
 */
export default function MapView({ points = [], connectOrder = false, tall, height, onMapClick, children, zoom }) {
  const { tileUrl } = useConfig();
  const valid = points.filter((p) => Number.isFinite(Number(p.latitude)) && Number.isFinite(Number(p.longitude)));
  const positions = useMemo(() => {
    return valid.map((p) => [Number(p.latitude), Number(p.longitude)]);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [JSON.stringify(valid.map((p) => [p.latitude, p.longitude]))]);

  const ordered = connectOrder ? valid.filter((p) => p.type === 'ITINERARY').map((p) => [Number(p.latitude), Number(p.longitude)]) : [];
  let itCounter = 0;

  return (
    <div className={`map-wrap ${tall ? 'tall' : ''}`} style={height ? { height } : undefined}>
      <MapContainer center={positions[0] || [20.59, 78.96]} zoom={positions.length ? 11 : 4} scrollWheelZoom style={{ height: '100%', width: '100%' }}>
        <TileLayer
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
          url={tileUrl || 'https://tile.openstreetmap.org/{z}/{x}/{y}.png'}
        />
        <FitBounds positions={positions} />
        {onMapClick && <ClickHandler onClick={onMapClick} />}
        {valid.map((p) => {
          const label = p.type === 'ITINERARY' ? String(++itCounter) : undefined;
          return (
            <Marker key={`${p.type}-${p.id}-${p.latitude}`} position={[Number(p.latitude), Number(p.longitude)]} icon={pinIcon(p.type, label)}>
              <Popup>
                <div style={{ minWidth: 160 }}>
                  <div className="xs muted">{TYPE_STYLE[p.type]?.name || p.type}</div>
                  <strong>{p.name}</strong>
                  {p.subtitle && <div className="xs muted">{p.subtitle}</div>}
                  <div style={{ marginTop: 6, display: 'flex', gap: 10 }}>
                    {p.link && <Link to={p.link}>Open →</Link>}
                    {p.directionsUrl && <a href={p.directionsUrl} target="_blank" rel="noreferrer">Directions ↗</a>}
                  </div>
                  {p.extra}
                </div>
              </Popup>
            </Marker>
          );
        })}
        {ordered.length > 1 && <Polyline positions={ordered} pathOptions={{ color: '#1f4d3a', weight: 2, dashArray: '6 8', opacity: 0.7 }} />}
        {children}
      </MapContainer>
    </div>
  );
}

function ClickHandler({ onClick }) {
  const map = useMap();
  useEffect(() => {
    const h = (e) => onClick([e.latlng.lat, e.latlng.lng]);
    map.on('click', h);
    return () => map.off('click', h);
  }, [map, onClick]);
  return null;
}

export function MapLegend({ types = ['DESTINATION', 'ATTRACTION', 'HOTEL', 'ITINERARY'] }) {
  return (
    <div className="map-legend">
      {types.map((t) => <span key={t}><i style={{ background: TYPE_STYLE[t].color }} />{TYPE_STYLE[t].name}</span>)}
    </div>
  );
}
