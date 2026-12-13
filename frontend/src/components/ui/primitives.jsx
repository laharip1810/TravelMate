import { useEffect, useRef, useState } from 'react';
import { AlertTriangle, CheckCircle2, ChevronLeft, ChevronRight, Info, Sparkles, Star, XCircle } from 'lucide-react';
import { STATUS_BADGE } from '../../utils/constants';
import { initials, titleCase } from '../../utils/format';
import { assetUrl } from '../../api/client';

export function Button({ variant = 'outline', size, icon: Icon, iconRight: IconRight, loading, block, className = '', children, ...rest }) {
  const cls = ['btn', variant !== 'outline' && `btn-${variant}`, size && `btn-${size}`, block && 'btn-block', className].filter(Boolean).join(' ');
  const iconOnly = !children;
  return (
    <button className={cls} style={iconOnly ? { width: size === 'sm' ? 34 : 42, padding: 0 } : undefined} disabled={loading || rest.disabled} {...rest}>
      {loading ? <span className="spinner" style={{ width: 16, height: 16, borderWidth: 2 }} /> : Icon && <Icon size={size === 'sm' ? 14 : 16} />}
      {children}
      {IconRight && !loading && <IconRight size={16} />}
    </button>
  );
}

export function Badge({ tone, children, className = '' }) {
  return <span className={`badge ${tone ? `badge-${tone}` : ''} ${className}`}>{children}</span>;
}

export function StatusBadge({ status }) {
  if (!status) return null;
  return <span className={`badge ${STATUS_BADGE[status] || ''}`}>{titleCase(status)}</span>;
}

export function Spinner({ large }) {
  return <span className={`spinner ${large ? 'spinner-lg' : ''}`} role="status" aria-label="Loading" />;
}

export function Loading({ label = 'Loading…' }) {
  return <div className="loading-block"><div className="stack" style={{ alignItems: 'center' }}><Spinner large /><span className="muted small">{label}</span></div></div>;
}

export function Skeleton({ height = 16, width = '100%', radius, style }) {
  return <div className="skeleton" style={{ height, width, borderRadius: radius, ...style }} />;
}

export function CardSkeletons({ count = 6, height = 300 }) {
  return (
    <div className="grid-auto">
      {Array.from({ length: count }).map((_, i) => (
        <div key={i} className="card card-flush">
          <Skeleton height={height * 0.6} radius={0} />
          <div style={{ padding: 20 }} className="stack-sm">
            <Skeleton height={18} width="70%" />
            <Skeleton height={12} width="50%" />
            <Skeleton height={12} width="85%" />
          </div>
        </div>
      ))}
    </div>
  );
}

export function EmptyState({ icon: Icon = Sparkles, title, children, action }) {
  return (
    <div className="empty">
      <div className="empty-icon"><Icon size={28} /></div>
      <h3>{title}</h3>
      {children && <p className="small">{children}</p>}
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}

export function ErrorState({ error, onRetry }) {
  return (
    <EmptyState icon={AlertTriangle} title="We couldn't load this" action={onRetry && <Button onClick={onRetry}>Try again</Button>}>
      {error?.message || 'Something went wrong.'}
    </EmptyState>
  );
}

export function Alert({ tone = 'info', title, children, className = '' }) {
  const icons = { info: Info, warning: AlertTriangle, danger: XCircle, success: CheckCircle2, ai: Sparkles };
  const Icon = icons[tone] || Info;
  return (
    <div className={`alert alert-${tone} ${className}`} role={tone === 'danger' ? 'alert' : undefined}>
      <Icon size={18} />
      <div>{title && <strong style={{ display: 'block', marginBottom: 2 }}>{title}</strong>}{children}</div>
    </div>
  );
}

export function Rating({ value, count }) {
  if (value === null || value === undefined) return null;
  return (
    <span className="rating"><Star size={14} /> {Number(value).toFixed(1)}{count !== undefined && <span className="muted" style={{ fontWeight: 500 }}>&nbsp;({count})</span>}</span>
  );
}

export function StarInput({ value, onChange }) {
  return (
    <div className="row" role="radiogroup" aria-label="Rating">
      {[1, 2, 3, 4, 5].map((n) => (
        <button key={n} type="button" aria-label={`${n} star`} onClick={() => onChange(n)}
          style={{ background: 'none', border: 0, cursor: 'pointer', padding: 2 }}>
          <Star size={24} color="#c29b4a" fill={n <= value ? "#c29b4a" : "none"} />
        </button>
      ))}
    </div>
  );
}

export function Progress({ value = 0 }) {
  const v = Math.max(0, Math.min(100, Number(value) || 0));
  const cls = Number(value) >= 100 ? 'over' : Number(value) >= 80 ? 'warn' : '';
  return <div className={`progress ${cls}`} role="progressbar" aria-valuenow={v} aria-valuemin={0} aria-valuemax={100}><span style={{ width: `${v}%` }} /></div>;
}

export function Avatar({ name, url, size = 38, large }) {
  const src = assetUrl(url);
  const style = large ? undefined : { width: size, height: size };
  return src
    ? <img className={`avatar ${large ? 'avatar-lg' : ''}`} style={style} src={src} alt={name} />
    : <span className={`avatar ${large ? 'avatar-lg' : ''}`} style={style}>{initials(name)}</span>;
}

/** Image with graceful gradient fallback when a remote photo fails to load. */
export function SmartImage({ src, alt, className, label }) {
  const [failed, setFailed] = useState(!src);
  useEffect(() => setFailed(!src), [src]);
  if (failed) return <div className={`img-fallback ${className || ''}`} aria-label={alt}>{label || alt}</div>;
  return <img src={assetUrl(src)} alt={alt} className={className} loading="lazy" onError={() => setFailed(true)} />;
}

/** Slim editorial title strip used across app pages. */
export function PageHeader({ title, subtitle, eyebrow, actions }) {
  return (
    <div className="page-band">
      <div className="between">
        <div>
          {eyebrow && <div className="eyebrow">{eyebrow}</div>}
          <h1>{title}</h1>
          {subtitle && <p>{subtitle}</p>}
        </div>
        {actions && <div className="row-wrap">{actions}</div>}
      </div>
    </div>
  );
}

export function Pagination({ page, totalPages, onChange }) {
  if (!totalPages || totalPages <= 1) return null;
  return (
    <nav className="pagination" aria-label="Pagination">
      <Button size="sm" icon={ChevronLeft} disabled={page <= 0} onClick={() => onChange(page - 1)} aria-label="Previous page" />
      <span className="small muted">Page {page + 1} of {totalPages}</span>
      <Button size="sm" icon={ChevronRight} disabled={page >= totalPages - 1} onClick={() => onChange(page + 1)} aria-label="Next page" />
    </nav>
  );
}

export function Tabs({ tabs, value, onChange }) {
  return (
    <div className="segmented" role="tablist">
      {tabs.map((t) => (
        <button key={t.value} role="tab" aria-selected={value === t.value} className={value === t.value ? 'active' : ''} onClick={() => onChange(t.value)}>
          {t.icon && <t.icon size={15} />}{t.label}
        </button>
      ))}
    </div>
  );
}

/** Counts up to a number when it first renders (respects reduced motion). */
export function AnimatedNumber({ value, format = (v) => Math.round(v).toLocaleString('en-IN'), duration = 900 }) {
  const target = Number(value) || 0;
  const [display, setDisplay] = useState(0);
  useEffect(() => {
    const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)')?.matches;
    if (reduce || !window.requestAnimationFrame) { setDisplay(target); return undefined; }
    let raf;
    const start = performance.now();
    const tick = (now) => {
      const p = Math.min(1, (now - start) / duration);
      const eased = 1 - Math.pow(1 - p, 3);
      setDisplay(target * eased);
      if (p < 1) raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [target, duration]);
  return <>{format(display)}</>;
}

/** A large editorial figure (number + label), not a boxed SaaS stat tile. */
export function StatCard({ icon: Icon, label, value, hint }) {
  return (
    <div className="figure">
      {Icon && <Icon size={18} className="figure-icon" />}
      <div className="figure-value">{value}</div>
      <div className="figure-label">{label}</div>
      {hint && <div className="xs faint">{hint}</div>}
    </div>
  );
}

/** Subtle 3D tilt that follows the pointer. Disabled for touch & reduced motion. */
export function TiltCard({ className = '', children, max = 6, ...rest }) {
  const ref = useRef(null);
  const onMove = (e) => {
    const el = ref.current;
    if (!el || window.matchMedia?.('(prefers-reduced-motion: reduce)')?.matches) return;
    const r = el.getBoundingClientRect();
    const x = (e.clientX - r.left) / r.width - 0.5;
    const y = (e.clientY - r.top) / r.height - 0.5;
    el.style.setProperty('--ry', `${(x * max).toFixed(2)}deg`);
    el.style.setProperty('--rx', `${(-y * max).toFixed(2)}deg`);
  };
  const reset = () => {
    ref.current?.style.setProperty('--rx', '0deg');
    ref.current?.style.setProperty('--ry', '0deg');
  };
  return <div ref={ref} className={`tilt ${className}`} onMouseMove={onMove} onMouseLeave={reset} {...rest}>{children}</div>;
}
