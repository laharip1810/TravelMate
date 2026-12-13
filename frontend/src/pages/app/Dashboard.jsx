import { useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  Search, Plus, ArrowRight, Sparkles, CalendarClock, Ticket, Wallet, Bell, Heart, History, Clock, MapPin,
  CheckCircle2, XCircle, Activity, Navigation,
} from 'lucide-react';
import { miscApi, groupApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { ErrorState, Loading, Progress, StatusBadge } from '../../components/ui/primitives';
import { DestinationCard, TripCard } from '../../components/trips/Cards';
import WikiImage from '../../components/media/WikiImage';
import { money, date, dateRange, relative, time, titleCase } from '../../utils/format';
import { getRecent } from '../../utils/recent';

function greeting() {
  const h = new Date().getHours();
  return h < 12 ? 'Good morning' : h < 17 ? 'Good afternoon' : 'Good evening';
}

export default function Dashboard() {
  const { user } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const [q, setQ] = useState('');
  const [ask, setAsk] = useState('');
  const { data, loading, error, reload } = useAsync(() => miscApi.dashboard(), []);
  const recent = useMemo(() => getRecent(), []);

  if (loading && !data) return <Loading label="Opening your travel journal…" />;
  if (error) return <div className="container mt-3"><ErrorState error={error} onRetry={reload} /></div>;

  const next = [...data.ongoingTrips, ...data.upcomingTrips, ...data.planningTrips];
  const heroTrip = next[0];
  const collage = [heroTrip && { title: heroTrip.wikipediaTitle, name: heroTrip.destinationName },
    ...data.recommendedDestinations.slice(0, 3).map((d) => ({ title: d.wikipediaTitle, name: d.name, category: d.category }))]
    .filter(Boolean).slice(0, 3);
  const usedPct = data.totalBudget > 0 ? Math.round((data.totalSpent / data.totalBudget) * 100) : 0;

  const respond = async (inv, accept) => {
    try {
      await (accept ? groupApi.accept(inv.id) : groupApi.reject(inv.id));
      toast.success(accept ? `You joined ${inv.tripName}` : 'Invitation declined');
      reload();
    } catch (e) { toast.error(e); }
  };

  return (
    <div className="journal">
      <section className="journal-hero">
        <div className="container journal-hero-grid">
          <div>
            <div className="eyebrow" style={{ color: 'var(--sand)' }}>{date(new Date(), { weekday: 'long', day: 'numeric', month: 'long' })}</div>
            <h1>{greeting()}, {data.greetingName}.</h1>
            <p className="hero-lede">
              {data.ongoingTrips.length ? `You're travelling in ${data.ongoingTrips[0].destinationName} right now.`
                : heroTrip ? `${heroTrip.name} is next - ${dateRange(heroTrip.startDate, heroTrip.endDate)}.`
                  : 'Where in India should we take you next?'}
            </p>
            <form className="hero-search compact" onSubmit={(e) => { e.preventDefault(); navigate(`/app/discover${q.trim() ? `?q=${encodeURIComponent(q.trim())}` : ''}`); }}>
              <Search size={19} />
              <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Search a destination, state or theme" aria-label="Search destinations" />
              <button className="btn btn-gold btn-sm" type="submit">Explore</button>
            </form>
            <div className="hero-figures">
              <div><strong>{data.ongoingCount + data.upcomingCount}</strong><span>trips ahead</span></div>
              <div><strong>{data.planningCount}</strong><span>in planning</span></div>
              <div><strong>{data.completedCount}</strong><span>completed</span></div>
              <div><strong>{data.unreadNotifications}</strong><span>new alerts</span></div>
            </div>
          </div>
          <div className="collage" aria-hidden="true">
            {collage.map((c, i) => (
              <div key={`${c.name}-${i}`} className={`collage-${i}`}><WikiImage title={c.title} name={c.name} category={c.category} credit={false} /></div>
            ))}
          </div>
        </div>
      </section>

      <div className="container">
        {data.pendingInvitations.length > 0 && (
          <div className="invite-strip">
            {data.pendingInvitations.map((inv) => (
              <div key={inv.id} className="invite">
                <Heart size={18} />
                <div className="grow"><strong>{inv.invitedByName}</strong> invited you to <strong>{inv.tripName}</strong> ({inv.destinationName}, {dateRange(inv.startDate, inv.endDate)}) as {titleCase(inv.role)}.</div>
                <button className="btn btn-sm btn-primary" onClick={() => respond(inv, true)}><CheckCircle2 size={15} /> Join</button>
                <button className="btn btn-sm btn-ghost" onClick={() => respond(inv, false)}><XCircle size={15} /> Decline</button>
              </div>
            ))}
          </div>
        )}

        <section className="journal-section">
          <div className="section-head">
            <h2>Your next journeys</h2>
            <Link to="/app/trips" className="btn btn-sm">All trips <ArrowRight size={15} /></Link>
          </div>
          <div className="pass-rail">
            {next.slice(0, 6).map((t) => <TripCard key={t.id} t={t} />)}
            <Link to="/app/trips/new" className="trip-pass new"><Plus size={28} /><strong>Plan a new trip</strong><span className="small muted">Pick a place, dates and budget</span></Link>
          </div>
        </section>

        <div className="journal-columns">
          <div className="stack">
            <section className="card">
              <div className="card-title"><h3><CalendarClock size={18} /> Coming up on your itinerary</h3>{heroTrip && <Link className="small" to={`/app/trips/${heroTrip.id}/itinerary`}>Open planner</Link>}</div>
              {data.upcomingItinerary.length === 0 ? (
                <p className="muted small">Nothing scheduled in the next two weeks. Add places from a destination guide or the itinerary planner.</p>
              ) : (
                <ol className="mini-timeline">
                  {data.upcomingItinerary.map((i) => (
                    <li key={i.id}>
                      <div className="mt-when"><strong>{date(i.date, { day: 'numeric', month: 'short' })}</strong><span>{i.startTime ? time(i.startTime) : 'Any time'}</span></div>
                      <div className="mt-what">
                        <Link to={`/app/trips/${i.tripId}/itinerary`} className="bold">{i.title}</Link>
                        <div className="xs faint">{i.tripName} · Day {i.dayNumber}{i.locationName ? ` · ${i.locationName}` : ''}</div>
                      </div>
                      {i.directionsUrl && <a className="icon-btn" href={i.directionsUrl} target="_blank" rel="noreferrer" aria-label="Directions"><Navigation size={15} /></a>}
                    </li>
                  ))}
                </ol>
              )}
            </section>

            {data.planningTrips.length > 0 && (
              <section className="card">
                <div className="card-title"><h3>Continue planning</h3></div>
                <div className="stack-sm">
                  {data.planningTrips.map((t) => (
                    <div key={t.id} className="continue-row">
                      <WikiImage title={t.wikipediaTitle} src={t.coverImage} name={t.destinationName} className="continue-img" credit={false} />
                      <div className="grow">
                        <Link to={`/app/trips/${t.id}`} className="bold">{t.name}</Link>
                        <div className="xs faint">{t.destinationName} · {dateRange(t.startDate, t.endDate)}</div>
                      </div>
                      <div className="row-wrap">
                        <Link className="btn btn-sm" to={`/app/trips/${t.id}/itinerary`}>Itinerary</Link>
                        <Link className="btn btn-sm btn-ghost" to={`/app/trips/${t.id}/bookings`}>Bookings</Link>
                      </div>
                    </div>
                  ))}
                </div>
              </section>
            )}

            <section className="card">
              <div className="card-title"><h3><Ticket size={18} /> Booking records</h3><Link className="small" to="/app/bookings">All records</Link></div>
              {data.upcomingBookings.length === 0 ? <p className="muted small">Booked a train, flight or hotel elsewhere? Record it here to keep PNRs and references together.</p> : (
                <div className="stack-sm">
                  {data.upcomingBookings.map((b) => (
                    <div key={b.id} className="booking-line">
                      <span className="bl-type">{titleCase(b.bookingType)}</span>
                      <div className="grow"><strong>{b.title}</strong><div className="xs faint">{b.startAt ? `${date(b.startAt)} · ${time(b.startAt.slice(11, 16))}` : 'Date not set'}{b.referenceNumber ? ` · ${b.referenceNumber}` : ''}</div></div>
                      <StatusBadge status={b.status} />
                    </div>
                  ))}
                </div>
              )}
            </section>
          </div>

          <div className="stack">
            <section className="card card-navy concierge-card">
              <div className="row mb-1"><Sparkles size={18} color="var(--gold)" /><strong>TravelMate AI</strong></div>
              <p className="concierge-tip">{data.aiSuggestion}</p>
              <form onSubmit={(e) => { e.preventDefault(); navigate(`/app/assistant${ask.trim() ? `?q=${encodeURIComponent(ask.trim())}` : ''}`); }} className="concierge-ask">
                <input value={ask} onChange={(e) => setAsk(e.target.value)} placeholder="Ask anything about your trip…" aria-label="Ask TravelMate AI" />
                <button className="btn btn-gold btn-sm" type="submit">Ask</button>
              </form>
            </section>

            <section className="card">
              <div className="card-title"><h3><Wallet size={18} /> Trip budgets</h3><Link className="small" to="/app/budget">Details</Link></div>
              <div className="budget-total">
                <div><span className="xs faint">Spent of planned</span><strong>{money(data.totalSpent, data.reportingCurrency)}</strong><span className="small muted"> / {money(data.totalBudget, data.reportingCurrency)}</span></div>
                <span className={`badge ${usedPct >= 100 ? 'badge-terra' : usedPct >= 80 ? 'badge-gold' : 'badge-forest'}`}>{usedPct}% used</span>
              </div>
              <div className="stack-sm mt-1">
                {data.budgetByTrip.map((b) => {
                  const pct = b.budget > 0 ? (b.spent / b.budget) * 100 : 0;
                  return (
                    <div key={b.tripId}>
                      <div className="between xs"><Link to={`/app/trips/${b.tripId}/budget`} className="bold">{b.tripName}</Link><span className="faint">{money(b.spent, b.currency)} / {money(b.budget, b.currency)}</span></div>
                      <Progress value={pct} />
                    </div>
                  );
                })}
                {data.budgetByTrip.length === 0 && <p className="muted small">Budgets appear once you plan a trip.</p>}
              </div>
              {data.rateNote && <p className="xs faint mt-1">{data.rateNote}</p>}
            </section>

            <section className="card">
              <div className="card-title"><h3><Bell size={18} /> Latest alerts</h3><Link className="small" to="/app/notifications">All</Link></div>
              {data.notifications.length === 0 ? <p className="muted small">You're all caught up.</p> : (
                <ul className="list-reset stack-sm">
                  {data.notifications.map((n) => (
                    <li key={n.id} className={`alert-line ${n.read ? '' : 'unread'}`}>
                      <div className="grow"><Link to={n.link || '/app/notifications'} className="bold small">{n.title}</Link><div className="xs faint">{relative(n.createdAt)}</div></div>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          </div>
        </div>

        {data.recommendedDestinations.length > 0 && (
          <section className="journal-section">
            <div className="section-head">
              <div><div className="eyebrow">Picked for you</div><h2>Good to visit this season</h2></div>
              <Link to="/app/discover" className="btn btn-sm">Discover more <ArrowRight size={15} /></Link>
            </div>
            <div className="postcard-grid">{data.recommendedDestinations.map((d) => <DestinationCard key={d.id} d={d} />)}</div>
          </section>
        )}

        <div className="journal-columns">
          <section>
            <div className="section-head"><h3><History size={18} /> Recently explored</h3></div>
            {recent.length === 0 ? <p className="muted small">Destinations you open appear here (stored on this device only).</p> : (
              <div className="chip-cloud">
                {recent.map((r) => (
                  <Link key={r.slug} to={`/app/destinations/${r.slug}`} className="recent-chip">
                    <WikiImage title={r.wikipediaTitle} src={r.mainImageUrl} name="" category={r.category} credit={false} />
                    <span><strong>{r.name}</strong><em>{r.stateName}</em></span>
                  </Link>
                ))}
              </div>
            )}
            <div className="section-head mt-3"><h3><Heart size={18} /> Saved places</h3><Link className="small" to="/app/saved">All saved</Link></div>
            {data.favourites.length === 0 ? <p className="muted small">Tap the heart on any destination to save it.</p> : (
              <div className="chip-cloud">
                {data.favourites.map((f) => (
                  <Link key={f.id} to={f.link?.startsWith('/destinations') ? `/app${f.link}` : f.link || '/app/saved'} className="recent-chip">
                    <WikiImage title={f.wikipediaTitle} src={f.imageUrl} name="" credit={false} />
                    <span><strong>{f.name}</strong><em>{f.subtitle}</em></span>
                  </Link>
                ))}
              </div>
            )}
          </section>
          <section>
            <div className="section-head"><h3><Activity size={18} /> Recent activity</h3></div>
            {data.recentActivity.length === 0 ? <p className="muted small">Expenses and booking records you or your group add will show up here.</p> : (
              <ol className="feed">
                {data.recentActivity.map((a, i) => (
                  <li key={i}>
                    <span className={`feed-dot ${a.kind.toLowerCase()}`}>{a.kind === 'EXPENSE' ? <Wallet size={13} /> : <Ticket size={13} />}</span>
                    <div className="grow"><Link to={a.link}>{a.title}</Link><div className="xs faint">{a.subtitle} · {relative(a.at)}</div></div>
                  </li>
                ))}
              </ol>
            )}
            {data.suggestedActivities.length > 0 && (
              <>
                <div className="section-head mt-3"><h3><MapPin size={18} /> Ideas for your next trip</h3><Link className="small" to="/app/activities">More ideas</Link></div>
                <ul className="list-reset stack-sm">
                  {data.suggestedActivities.slice(0, 4).map((r) => (
                    <li key={r.activity.id} className="idea-line">
                      <Clock size={14} />
                      <div className="grow"><strong>{r.activity.name}</strong><div className="xs faint">{r.activity.destinationName} · {r.reasons.slice(0, 2).join(' · ')}</div></div>
                    </li>
                  ))}
                </ul>
              </>
            )}
          </section>
        </div>
      </div>
    </div>
  );
}
