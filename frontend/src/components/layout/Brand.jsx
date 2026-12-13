import { Link } from 'react-router-dom';

export function BrandMark({ size = 34 }) {
  return (
    <svg className="brand-mark" width={size} height={size} viewBox="0 0 64 64" aria-hidden="true">
      <rect width="64" height="64" rx="14" fill="#0e1a2b" />
      <circle cx="32" cy="32" r="19" fill="none" stroke="#c29b4a" strokeWidth="2.5" />
      <path d="M32 15l4.5 13.5L50 32l-13.5 4.5L32 50l-4.5-13.5L14 32l13.5-4.5z" fill="#f6efe2" />
      <circle cx="32" cy="32" r="3.2" fill="#4e8b8a" />
    </svg>
  );
}

export default function Brand({ to = '/', light }) {
  return (
    <Link to={to} className={`brand ${light ? 'light' : ''}`} aria-label="TravelMate home">
      <BrandMark />
      <span>TravelMate<small>India Edition</small></span>
    </Link>
  );
}
