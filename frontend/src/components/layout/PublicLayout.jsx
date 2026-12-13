import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom';
import { Menu, X } from 'lucide-react';
import Brand from './Brand';
import { useAuth } from '../../context/AuthContext';

export function Navbar() {
  const { user } = useAuth();
  const { pathname } = useLocation();
  const [open, setOpen] = useState(false);
  const [scrolled, setScrolled] = useState(false);
  const overHero = pathname === '/';
  useEffect(() => setOpen(false), [pathname]);
  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 40);
    onScroll();
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);
  return (
    <header className={`site-nav ${overHero ? 'over-hero' : ''} ${scrolled ? 'scrolled' : ''}`}>
      <div className="container">
        <Brand />
        <nav className={`site-links ${open ? 'open' : ''}`} aria-label="Main">
          <NavLink to="/explore" end>Explore India</NavLink>
          <NavLink to="/states">States &amp; UTs</NavLink>
          <NavLink to="/states/telangana">Telangana</NavLink>
          <NavLink to="/about">How it works</NavLink>
        </nav>
        <div className="site-actions">
          {user ? (
            <Link to="/app" className="btn btn-primary btn-sm">My journal</Link>
          ) : (
            <>
              <Link to="/login" className="btn btn-ghost btn-sm hide-sm" style={overHero && !scrolled ? { color: '#fff' } : undefined}>Sign in</Link>
              <Link to="/register" className="btn btn-gold btn-sm">Start planning</Link>
            </>
          )}
          <button className="icon-btn nav-toggle" onClick={() => setOpen((v) => !v)} aria-label="Toggle menu">{open ? <X /> : <Menu />}</button>
        </div>
      </div>
    </header>
  );
}

export function Footer() {
  return (
    <footer className="site-footer">
      <div className="container">
        <div className="footer-grid">
          <div>
            <Brand light />
            <p className="small mt-2" style={{ maxWidth: 340 }}>
              An India-first travel planner: explore all 28 states and 8 union territories, plan day by day,
              keep your booking records together and split costs with your group.
            </p>
          </div>
          <div>
            <h4>Explore</h4>
            <ul>
              <li><Link to="/explore">All destinations</Link></li>
              <li><Link to="/states">States &amp; union territories</Link></li>
              <li><Link to="/explore?category=Hill%20Station">Hill stations</Link></li>
              <li><Link to="/explore?category=Heritage">Heritage</Link></li>
            </ul>
          </div>
          <div>
            <h4>Plan</h4>
            <ul>
              <li><Link to="/app/trips/new">Start a trip</Link></li>
              <li><Link to="/app/assistant">TravelMate AI</Link></li>
              <li><Link to="/app/bookings">Booking records</Link></li>
              <li><Link to="/app/budget">Budget &amp; expenses</Link></li>
            </ul>
          </div>
          <div>
            <h4>About</h4>
            <ul>
              <li><Link to="/about">How TravelMate works</Link></li>
              <li><Link to="/about#data">About our data</Link></li>
              <li><a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noreferrer">Map data © OpenStreetMap</a></li>
            </ul>
          </div>
        </div>
        <div className="footer-bottom">
          <span>© {new Date().getFullYear()} TravelMate · A final-year B.Tech CSE project</span>
          <span>Destination data is curated for planning; verify timings and fees with official sources.</span>
        </div>
      </div>
    </footer>
  );
}

export default function PublicLayout() {
  const { pathname } = useLocation();
  useEffect(() => { window.scrollTo(0, 0); }, [pathname]);
  return (
    <>
      <Navbar />
      <main key={pathname} className="page-enter"><Outlet /></main>
      <Footer />
    </>
  );
}
