import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Search, ArrowRight, CalendarRange, Ticket, Wallet, Sparkles, Map as MapIcon, Users, Compass } from 'lucide-react';
import { destinationApi, stateApi } from '../../api';
import WikiImage from '../../components/media/WikiImage';
import { DestinationCard, StateCard } from '../../components/trips/Cards';
import { CardSkeletons } from '../../components/ui/primitives';
import { SHOWCASE } from '../../utils/constants';
import { useReveal } from '../../hooks/useAsync';
import { useConfig } from '../../context/ConfigContext';

export default function Landing() {
  const navigate = useNavigate();
  const config = useConfig();
  const [q, setQ] = useState('');
  const [slide, setSlide] = useState(0);
  const [featured, setFeatured] = useState(null);
  const [states, setStates] = useState([]);
  useReveal();

  useEffect(() => {
    destinationApi.featured().then(setFeatured).catch(() => setFeatured([]));
    stateApi.list().then(setStates).catch(() => {});
    const t = setInterval(() => setSlide((s) => (s + 1) % SHOWCASE.length), 6000);
    return () => clearInterval(t);
  }, []);

  const search = (e) => { e.preventDefault(); navigate(`/explore${q.trim() ? `?q=${encodeURIComponent(q.trim())}` : ''}`); };
  const pick = ['telangana', 'kerala', 'rajasthan', 'himachal-pradesh', 'meghalaya', 'ladakh', 'goa', 'andaman-and-nicobar-islands'];
  const highlightStates = pick.map((p) => states.find((s) => s.slug === p)).filter(Boolean);

  return (
    <>
      <section className="hero-full">
        {SHOWCASE.map((s, i) => (
          <div key={s.title} className={`hero-slide ${i === slide ? 'on' : ''}`} aria-hidden={i !== slide}>
            <WikiImage title={s.title} name={s.caption} eager={i === 0} credit={i === slide} bare />
          </div>
        ))}
        <div className="hero-shade" />
        <div className="container hero-copy">
          <div className="eyebrow" style={{ color: 'var(--sand)' }}>India, planned beautifully</div>
          <h1>From the backwaters of Kerala<br />to the passes of Ladakh.</h1>
          <p className="hero-lede">
            Explore {config.destinationCount || 250}+ real places across all 28 states and 8 union territories,
            plan day by day, keep every booking record in one place and split costs with friends.
          </p>
          <form className="hero-search" onSubmit={search} role="search">
            <Search size={20} />
            <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Try “Hampi”, “waterfalls in Telangana”, “hill station”" aria-label="Search destinations" />
            <button className="btn btn-gold" type="submit">Explore <ArrowRight size={16} /></button>
          </form>
          <div className="hero-caption">
            <span>{SHOWCASE[slide].caption}</span>
            <div className="hero-dots">{SHOWCASE.map((s, i) => <button key={s.title} className={i === slide ? 'on' : ''} onClick={() => setSlide(i)} aria-label={`Show ${s.caption}`} />)}</div>
          </div>
        </div>
      </section>

      <section className="container section reveal">
        <div className="section-head">
          <div>
            <div className="eyebrow">36 regions, one planner</div>
            <h2>Start with a state</h2>
          </div>
          <Link to="/states" className="btn">All states &amp; UTs <ArrowRight size={16} /></Link>
        </div>
        <div className="state-rail">
          {highlightStates.map((s) => <StateCard key={s.id} s={s} />)}
        </div>
      </section>

      <section className="container section reveal">
        <div className="section-head">
          <div>
            <div className="eyebrow">Most loved</div>
            <h2>Places travellers keep coming back to</h2>
          </div>
          <Link to="/explore" className="btn">Explore all <ArrowRight size={16} /></Link>
        </div>
        {featured === null ? <CardSkeletons count={4} /> : (
          <div className="postcard-grid">
            {featured.slice(0, 8).map((d, i) => <DestinationCard key={d.id} d={d} wide={i === 0} />)}
          </div>
        )}
      </section>

      <section className="journey reveal">
        <div className="container journey-grid">
          <div>
            <div className="eyebrow" style={{ color: 'var(--sand)' }}>How a trip comes together</div>
            <h2>A travel journal that does the planning with you</h2>
            <p className="muted-light">TravelMate never pretends to be a booking engine. You book with IRCTC, airlines and hotels
              you trust - TravelMate keeps the plan, the records and the money straight.</p>
            <Link to="/register" className="btn btn-gold btn-lg mt-2">Create your free journal</Link>
          </div>
          <ol className="journey-steps">
            <li><Compass /><div><strong>Discover</strong><span>Real destinations by state, district and category, with seasons and estimated budgets.</span></div></li>
            <li><CalendarRange /><div><strong>Plan day by day</strong><span>Drag places into a timeline; overlapping times are flagged instantly.</span></div></li>
            <li><Ticket /><div><strong>Record bookings</strong><span>Keep PNRs, hotel references and provider links together - with statuses and reminders.</span></div></li>
            <li><Wallet /><div><strong>Track &amp; split</strong><span>Budgets in INR (or any currency), category charts, and who-owes-whom settlements.</span></div></li>
            <li><MapIcon /><div><strong>Navigate</strong><span>OpenStreetMap views and one-tap Google Maps directions for every stop.</span></div></li>
            <li><Sparkles /><div><strong>Ask TravelMate AI</strong><span>A Gemini-powered concierge that knows your trip - and says when something is an estimate.</span></div></li>
          </ol>
        </div>
      </section>

      <section className="container section reveal">
        <div className="split-feature">
          <WikiImage title="Ramappa Temple" name="Ramappa Temple" category="Heritage" className="split-img" />
          <div>
            <div className="eyebrow">Spotlight · Telangana</div>
            <h2>Kakatiya temples, forest lakes and the City of Pearls</h2>
            <p className="muted">Hyderabad's biryani and Charminar, the UNESCO-listed Ramappa Temple, Laknavaram's suspension bridge
              and the monsoon roar of Bogatha - see a suggested route, map and every place in one guide.</p>
            <div className="row-wrap mt-2">
              <Link to="/states/telangana" className="btn btn-primary">Open the Telangana guide</Link>
              <Link to="/destinations/hyderabad" className="btn">Hyderabad</Link>
            </div>
          </div>
        </div>
      </section>

      <section className="container section reveal">
        <div className="cta-card">
          <Users size={28} />
          <div className="grow">
            <h3>Travelling as a group?</h3>
            <p className="muted" style={{ margin: 0 }}>Invite friends as members or viewers, suggest activities, and settle up fairly at the end.</p>
          </div>
          <Link to="/register" className="btn btn-primary">Plan together</Link>
        </div>
      </section>
    </>
  );
}
