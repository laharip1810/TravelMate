/** "Recently explored" destinations, remembered on this device only (localStorage). */
const KEY = 'travelmate.recent';
const MAX = 8;

export function getRecent() {
  try { return JSON.parse(localStorage.getItem(KEY)) || []; } catch { return []; }
}

export function pushRecent(d) {
  if (!d?.slug) return;
  try {
    const item = { slug: d.slug, name: d.name, stateName: d.stateName, category: d.category, wikipediaTitle: d.wikipediaTitle, mainImageUrl: d.mainImageUrl, at: Date.now() };
    const list = [item, ...getRecent().filter((x) => x.slug !== d.slug)].slice(0, MAX);
    localStorage.setItem(KEY, JSON.stringify(list));
  } catch { /* storage unavailable */ }
}
