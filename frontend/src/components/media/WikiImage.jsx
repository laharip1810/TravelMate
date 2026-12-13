import { useEffect, useState } from 'react';
import { Mountain, Waves, Landmark, Trees, Building2, Tent, Sun, Ship, Compass, Flower2, Droplets, PawPrint, Palette } from 'lucide-react';

/**
 * Real photographs for real places: loads the lead image of the destination's Wikipedia article
 * (Wikimedia Commons) at runtime and credits it. When no image is available - or the network blocks
 * it - a descriptive illustrated fallback is shown instead of an unrelated stock photo.
 */
const cache = new Map();
const SS_KEY = 'travelmate.wikiimg';

function readStore() {
  try { return JSON.parse(sessionStorage.getItem(SS_KEY)) || {}; } catch { return {}; }
}
function writeStore(title, value) {
  try { const s = readStore(); s[title] = value; sessionStorage.setItem(SS_KEY, JSON.stringify(s)); } catch { /* ignore */ }
}

export function fetchWikiImage(title) {
  if (!title) return Promise.resolve(null);
  if (cache.has(title)) return cache.get(title);
  const stored = readStore()[title];
  if (stored !== undefined) {
    const p = Promise.resolve(stored);
    cache.set(title, p);
    return p;
  }
  const url = `https://en.wikipedia.org/api/rest_v1/page/summary/${encodeURIComponent(title.replace(/ /g, '_'))}`;
  const p = fetch(url, { headers: { Accept: 'application/json' } })
    .then((r) => (r.ok ? r.json() : null))
    .then((j) => {
      const thumb = j?.type === 'disambiguation' ? null : j?.thumbnail?.source;
      const value = thumb ? {
        thumb,
        large: thumb.replace(/\/(\d+)px-/, '/960px-'),
        page: j?.content_urls?.desktop?.page || `https://en.wikipedia.org/wiki/${encodeURIComponent(title)}`,
      } : null;
      writeStore(title, value);
      return value;
    })
    .catch(() => null);
  cache.set(title, p);
  return p;
}

const LOOKS = {
  'Hill Station': { icon: Mountain, bg: 'linear-gradient(135deg,#1f4d3a,#4e8b8a)' },
  Beach: { icon: Waves, bg: 'linear-gradient(135deg,#3d7473,#c29b4a)' },
  Island: { icon: Ship, bg: 'linear-gradient(135deg,#22364f,#4e8b8a)' },
  Heritage: { icon: Landmark, bg: 'linear-gradient(135deg,#7a4a2a,#c29b4a)' },
  Pilgrimage: { icon: Flower2, bg: 'linear-gradient(135deg,#b65a3c,#c29b4a)' },
  Spiritual: { icon: Sun, bg: 'linear-gradient(135deg,#a7823a,#b65a3c)' },
  Wildlife: { icon: PawPrint, bg: 'linear-gradient(135deg,#1f4d3a,#6b7a3a)' },
  Nature: { icon: Trees, bg: 'linear-gradient(135deg,#1f4d3a,#3d7473)' },
  Waterfall: { icon: Droplets, bg: 'linear-gradient(135deg,#22364f,#3d7473)' },
  Lake: { icon: Droplets, bg: 'linear-gradient(135deg,#16263c,#4e8b8a)' },
  Backwaters: { icon: Waves, bg: 'linear-gradient(135deg,#1f4d3a,#4e8b8a)' },
  Desert: { icon: Sun, bg: 'linear-gradient(135deg,#a7823a,#d9c4a0)' },
  Adventure: { icon: Tent, bg: 'linear-gradient(135deg,#16263c,#a7823a)' },
  City: { icon: Building2, bg: 'linear-gradient(135deg,#0e1a2b,#22364f)' },
  Cultural: { icon: Palette, bg: 'linear-gradient(135deg,#b65a3c,#22364f)' },
};

export function Fallback({ name, category, bare = false }) {
  const look = LOOKS[category] || { icon: Compass, bg: 'linear-gradient(135deg,#0e1a2b,#4e8b8a)' };
  const Icon = look.icon;
  return (
    <div className={`img-fallback${bare ? ' bare' : ''}`} style={{ background: look.bg }} role="img" aria-label={`${name || 'Destination'} illustration`}>
      <div>
        <div className="fb-icon"><Icon size={22} /></div>
        {!bare && name && <div className="fb-name">{name}</div>}
        {!bare && category && <div className="xs" style={{ opacity: .8, marginTop: 4 }}>{category}</div>}
      </div>
    </div>
  );
}

export default function WikiImage({ title, src, name, category, alt, className = '', credit = true, eager = false, bare = false, style }) {
  const [img, setImg] = useState(src ? { large: src, thumb: src, page: null, own: true } : null);
  const [stage, setStage] = useState('large');
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let alive = true;
    setFailed(false);
    setStage('large');
    if (src) { setImg({ large: src, thumb: src, page: null, own: true }); return undefined; }
    setImg(null);
    if (!title) { setFailed(true); return undefined; }
    fetchWikiImage(title).then((v) => { if (!alive) return; if (v) setImg(v); else setFailed(true); });
    return () => { alive = false; };
  }, [title, src]);

  const onError = () => {
    if (stage === 'large' && img && img.thumb !== img.large) setStage('thumb');
    else setFailed(true);
  };

  return (
    <div className={`img-frame ${className}`} style={style}>
      {(!img || failed) && <Fallback name={name} category={category} bare={bare} />}
      {img && !failed && (
        <img src={stage === 'large' ? img.large : img.thumb} alt={alt || name || title || ''}
          loading={eager ? 'eager' : 'lazy'} decoding="async" onError={onError} />
      )}
      {credit && img && !failed && !img.own && (
        <span className="img-credit">Photo: <a href={img.page} target="_blank" rel="noreferrer">Wikimedia Commons</a></span>
      )}
    </div>
  );
}
