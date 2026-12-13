import { useEffect, useRef, useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  Bell, Compass, Briefcase, CalendarRange, Map as MapIcon, Heart, Wallet, Users, Sparkles, Home, LayoutGrid,
  UserRound, Settings, LogOut, Shield, Ticket, BedDouble, TrainFront, Star, X,
} from 'lucide-react';
import Brand from './Brand';
import { Avatar } from '../ui/primitives';
import { useAuth } from '../../context/AuthContext';
import { notificationApi } from '../../api';
import FloatingAssistant from '../assistant/FloatingAssistant';

export const SECTIONS = [
  { to: '/app/discover', label: 'Discover', icon: Compass },
  { to: '/app/trips', label: 'My Trips', icon: Briefcase },
  { to: '/app/itineraries', label: 'Itineraries', icon: CalendarRange },
  { to: '/app/maps', label: 'Maps', icon: MapIcon },
  { to: '/app/saved', label: 'Saved Places', icon: Heart },
  { to: '/app/budget', label: 'Budget & Expenses', icon: Wallet },
  { to: '/app/group', label: 'Group Travel', icon: Users },
  { to: '/app/assistant', label: 'TravelMate AI', icon: Sparkles },
];

const MORE = [
  { to: '/app/itineraries', label: 'Itineraries', icon: CalendarRange },
  { to: '/app/maps', label: 'Maps', icon: MapIcon },
  { to: '/app/saved', label: 'Saved', icon: Heart },
  { to: '/app/budget', label: 'Budget', icon: Wallet },
  { to: '/app/group', label: 'Group', icon: Users },
  { to: '/app/bookings', label: 'Bookings', icon: Ticket },
  { to: '/app/stays', label: 'Stays', icon: BedDouble },
  { to: '/app/transport', label: 'Transport', icon: TrainFront },
  { to: '/app/notifications', label: 'Alerts', icon: Bell },
  { to: '/app/profile', label: 'Profile', icon: UserRound },
  { to: '/app/settings', label: 'Settings', icon: Settings },
  { to: '/app/reviews', label: 'My reviews', icon: Star },
];

function UserMenu({ user, isAdmin, onLogout }) {
  const [open, setOpen] = useState(false);
  const ref = useRef(null);
  const { pathname } = useLocation();
  useEffect(() => setOpen(false), [pathname]);
  useEffect(() => {
    const close = (e) => { if (ref.current && !ref.current.contains(e.target)) setOpen(false); };
    document.addEventListener('mousedown', close);
    return () => document.removeEventListener('mousedown', close);
  }, []);
  return (
    <div className="user-menu" ref={ref}>
      <button className="user-chip" onClick={() => setOpen((v) => !v)} aria-haspopup="menu" aria-expanded={open}>
        <Avatar name={user.fullName} url={user.avatarUrl} size={30} />
        <span className="name">{user.fullName.split(' ')[0]}</span>
      </button>
      {open && (
        <div className="dropdown" role="menu">
          <div className="small faint" style={{ padding: '6px 12px 8px' }}>{user.email}</div>
          <Link to="/app/profile"><UserRound /> Profile &amp; preferences</Link>
          <Link to="/app/bookings"><Ticket /> Booking records</Link>
          <Link to="/app/stays"><BedDouble /> Stays</Link>
          <Link to="/app/transport"><TrainFront /> Transport planner</Link>
          <Link to="/app/reviews"><Star /> My reviews</Link>
          <Link to="/app/settings"><Settings /> Account settings</Link>
          {isAdmin && <Link to="/admin"><Shield /> Admin console</Link>}
          <button onClick={onLogout}><LogOut /> Sign out</button>
        </div>
      )}
    </div>
  );
}

export default function AppLayout() {
  const { user, isAdmin, logout } = useAuth();
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const [unread, setUnread] = useState(0);
  const [sheet, setSheet] = useState(false);

  useEffect(() => { window.scrollTo(0, 0); setSheet(false); }, [pathname]);
  useEffect(() => {
    let alive = true;
    const load = () => notificationApi.unreadCount().then((r) => alive && setUnread(r.count)).catch(() => {});
    load();
    const t = setInterval(load, 60000);
    return () => { alive = false; clearInterval(t); };
  }, [pathname]);

  const onLogout = async () => { await logout(); navigate('/'); };

  return (
    <div className="app">
      <header className="app-top">
        <div className="container">
          <Brand to="/app" light />
          <nav className="app-sections" aria-label="Sections">
            {SECTIONS.map((s) => (
              <NavLink key={s.to} to={s.to}><s.icon /> {s.label}</NavLink>
            ))}
          </nav>
          <div className="app-actions">
            <Link to="/app/notifications" className="icon-btn" aria-label={`Notifications${unread ? ` (${unread} unread)` : ''}`}>
              <Bell />{unread > 0 && <span className="dot" />}
            </Link>
            {user && <UserMenu user={user} isAdmin={isAdmin} onLogout={onLogout} />}
          </div>
        </div>
      </header>

      <main className="app-main">
        <div key={pathname.split('/').slice(0, 4).join('/')} className="page-enter"><Outlet /></div>
      </main>

      <nav className="tabbar" aria-label="Quick navigation">
        <NavLink to="/app" end><Home /> Home</NavLink>
        <NavLink to="/app/discover"><Compass /> Discover</NavLink>
        <NavLink to="/app/trips"><Briefcase /> Trips</NavLink>
        <NavLink to="/app/assistant"><Sparkles /> AI</NavLink>
        <button onClick={() => setSheet(true)} aria-label="More sections"><LayoutGrid /> More</button>
      </nav>
      {sheet && (
        <>
          <div className="sheet-backdrop" onClick={() => setSheet(false)} />
          <div className="sheet" role="dialog" aria-label="More sections">
            <div className="between mb-2"><h3 style={{ margin: 0 }}>Go to</h3><button className="icon-btn" onClick={() => setSheet(false)} aria-label="Close"><X /></button></div>
            <div className="sheet-grid">
              {MORE.map((m) => <Link key={m.to} to={m.to}><m.icon /> {m.label}</Link>)}
              {isAdmin && <Link to="/admin"><Shield /> Admin</Link>}
            </div>
            <button className="btn btn-block mt-2" onClick={onLogout}><LogOut /> Sign out</button>
          </div>
        </>
      )}
      {!pathname.startsWith('/app/assistant') && <FloatingAssistant />}
    </div>
  );
}
