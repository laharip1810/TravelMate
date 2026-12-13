import { describe, expect, it } from 'vitest';
import { mapsDirections, mapsNearby, mapsRoute, mapsSearch, placeLabel } from '../utils/maps';
import { getRecent, pushRecent } from '../utils/recent';

describe('Google Maps hand-off links (no API key)', () => {
  it('builds search, directions and nearby URLs with the Maps URLs API', () => {
    expect(mapsSearch('Charminar, Hyderabad, India')).toBe('https://www.google.com/maps/search/?api=1&query=Charminar%2C%20Hyderabad%2C%20India');
    expect(mapsDirections('Warangal')).toBe('https://www.google.com/maps/dir/?api=1&destination=Warangal');
    expect(mapsDirections('Warangal', 'Hyderabad', 'driving')).toContain('origin=Hyderabad&destination=Warangal&travelmode=driving');
    expect(mapsNearby('homestays', 'Coorg')).toContain('homestays%20near%20Coorg');
  });
  it('builds multi-stop routes with capped waypoints', () => {
    expect(mapsRoute(['A', 'B', 'C'])).toBe('https://www.google.com/maps/dir/?api=1&origin=A&destination=C&waypoints=B');
    const url = mapsRoute(Array.from({ length: 15 }, (_, i) => `S${i}`));
    expect(url.split('%7C')).toHaveLength(8);
    expect(mapsRoute([])).toBeNull();
  });
  it('labels places with India once', () => {
    expect(placeLabel('Laknavaram Lake', 'Mulugu')).toBe('Laknavaram Lake, Mulugu, India');
    expect(placeLabel('Delhi, India')).toBe('Delhi, India');
  });
});

describe('recently explored destinations (this device only)', () => {
  it('keeps the newest first without duplicates', () => {
    localStorage.clear();
    pushRecent({ slug: 'hampi', name: 'Hampi' });
    pushRecent({ slug: 'munnar', name: 'Munnar' });
    pushRecent({ slug: 'hampi', name: 'Hampi' });
    expect(getRecent().map((r) => r.slug)).toEqual(['hampi', 'munnar']);
  });
});
