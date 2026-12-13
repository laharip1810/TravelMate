import { NavLink, Outlet } from 'react-router-dom';
import { Flag, Gauge, Users, MapPinned, Landmark, Compass, BedDouble, TrainFront, Upload, IndianRupee, Star, BarChart3 } from 'lucide-react';

const TABS = [
  { to: '/admin', label: 'Overview', icon: Gauge, end: true },
  { to: '/admin/users', label: 'Users', icon: Users },
  { to: '/admin/catalog/states', label: 'States & UTs', icon: Flag },
  { to: '/admin/catalog/destinations', label: 'Destinations', icon: MapPinned },
  { to: '/admin/catalog/attractions', label: 'Attractions', icon: Landmark },
  { to: '/admin/catalog/activities', label: 'Activities', icon: Compass },
  { to: '/admin/catalog/hotels', label: 'Stays', icon: BedDouble },
  { to: '/admin/catalog/transport', label: 'Transport', icon: TrainFront },
  { to: '/admin/import', label: 'Bulk import', icon: Upload },
  { to: '/admin/rates', label: 'Currency rates', icon: IndianRupee },
  { to: '/admin/reviews', label: 'Reviews', icon: Star },
  { to: '/admin/analytics', label: 'Analytics', icon: BarChart3 },
];

/** Admin console: same top shell as travellers, with a contextual tab strip for admin tasks. */
export default function AdminShell() {
  return (
    <div className="container">
      <div className="page-band">
        <div className="eyebrow">Admin console</div>
        <h1>Run TravelMate</h1>
        <p>Curate India's catalogue, import data in bulk, manage users and keep currency rates honest.</p>
      </div>
      <nav className="underline-tabs mb-3" aria-label="Admin sections">
        {TABS.map((t) => <NavLink key={t.to} to={t.to} end={t.end}><t.icon /> {t.label}</NavLink>)}
      </nav>
      <Outlet />
    </div>
  );
}
