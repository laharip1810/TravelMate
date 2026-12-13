const SYMBOLS = { INR: '₹', USD: '$', EUR: '€', GBP: '£', AED: 'AED ', SGD: 'S$', JPY: '¥', THB: '฿', AUD: 'A$' };
const ZERO_DECIMAL = new Set(['JPY']);

/** Formats a money amount (BigDecimal string/number from the API) without floating point surprises in display. */
export function money(amount, currency = 'INR', opts = {}) {
  if (amount === null || amount === undefined || amount === '') return '—';
  const n = Number(amount);
  if (Number.isNaN(n)) return '—';
  const digits = opts.compact ? 0 : ZERO_DECIMAL.has(currency) ? 0 : (Number.isInteger(n) && !opts.decimals ? 0 : 2);
  const locale = currency === 'INR' ? 'en-IN' : 'en-US';
  const body = new Intl.NumberFormat(locale, {
    minimumFractionDigits: digits,
    maximumFractionDigits: digits,
    notation: opts.compact && Math.abs(n) >= 100000 ? 'compact' : 'standard',
  }).format(n);
  return `${SYMBOLS[currency] ?? currency + ' '}${body}`;
}

export function currencySymbol(c) { return SYMBOLS[c] ?? c; }

export function date(value, opts = { day: 'numeric', month: 'short', year: 'numeric' }) {
  if (!value) return '—';
  const d = typeof value === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(value) ? new Date(value + 'T00:00:00') : new Date(value);
  return Number.isNaN(d.getTime()) ? '—' : d.toLocaleDateString('en-GB', opts);
}

export function dateRange(start, end) {
  if (!start) return '—';
  return `${date(start, { day: 'numeric', month: 'short' })} – ${date(end)}`;
}

export function dateTime(value) {
  if (!value) return '—';
  const d = new Date(value);
  return d.toLocaleString('en-GB', { day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' });
}

export function relative(value) {
  if (!value) return '';
  const diff = (Date.now() - new Date(value).getTime()) / 1000;
  if (diff < 60) return 'just now';
  if (diff < 3600) return `${Math.floor(diff / 60)} min ago`;
  if (diff < 86400) return `${Math.floor(diff / 3600)} h ago`;
  if (diff < 86400 * 7) return `${Math.floor(diff / 86400)} d ago`;
  return date(value);
}

export function time(value) {
  if (!value) return '';
  return value.slice(0, 5);
}

export function duration(minutes) {
  if (minutes == null) return '';
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  return h ? `${h}h${m ? ` ${m}m` : ''}` : `${m}m`;
}

export function hours(h) {
  const n = Number(h);
  if (!n) return '';
  return n < 1 ? `${Math.round(n * 60)} min` : `${n % 1 === 0 ? n : n.toFixed(1)} h`;
}

export function titleCase(s) {
  if (!s) return '';
  return s.toLowerCase().replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
}

export function initials(name = '') {
  return name.split(' ').filter(Boolean).slice(0, 2).map((p) => p[0].toUpperCase()).join('') || 'TM';
}

export function daysUntil(dateStr) {
  if (!dateStr) return null;
  const today = new Date(); today.setHours(0, 0, 0, 0);
  const d = new Date(dateStr + 'T00:00:00');
  return Math.round((d - today) / 86400000);
}

export function todayIso(offsetDays = 0) {
  const d = new Date();
  d.setDate(d.getDate() + offsetDays);
  const tz = d.getTimezoneOffset() * 60000;
  return new Date(d - tz).toISOString().slice(0, 10);
}

export function addDaysIso(iso, days) {
  const d = new Date(iso + 'T00:00:00');
  d.setDate(d.getDate() + days);
  const tz = d.getTimezoneOffset() * 60000;
  return new Date(d - tz).toISOString().slice(0, 10);
}

export function percent(n) {
  const v = Number(n);
  return Number.isNaN(v) ? '0%' : `${v % 1 === 0 ? v : v.toFixed(1)}%`;
}
