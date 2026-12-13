import { Link } from 'react-router-dom';
import { Compass, ShieldCheck, HeartHandshake, Map as MapIcon, Sparkles, Ticket, Database } from 'lucide-react';
import { PageHeader } from '../../components/ui/primitives';
import WikiImage from '../../components/media/WikiImage';
import { useConfig } from '../../context/ConfigContext';

export default function About() {
  const config = useConfig();
  return (
    <div className="container">
      <PageHeader eyebrow="How TravelMate works" title="A travel journal for India - honest about what it knows"
        subtitle="Plan with real places, record what you book elsewhere, and keep the group's money straight." />
      <div className="split-feature">
        <WikiImage title="Golden Temple" name="Golden Temple, Amritsar" category="Spiritual" className="split-img" />
        <div className="stack">
          {[
            [Compass, 'India first', `All 28 states and 8 union territories, ${config.destinationCount || 250}+ real destinations, districts, attractions and seasons.`],
            [Ticket, 'Booking records, not bookings', 'TravelMate never takes payments or reservations. You book with IRCTC, airlines, hotels or booking sites and record the PNR or reference here - with statuses, reminders and expense tracking.'],
            [HeartHandshake, 'Better together', 'Invite friends as members or viewers; roles are enforced on the server. Split expenses equally or by custom amounts and settle up.'],
            [MapIcon, 'Open maps + Google Maps hand-off', 'OpenStreetMap shows where things are; one tap opens directions in Google Maps. No paid map subscription.'],
            [Sparkles, 'TravelMate AI', 'Google Gemini, called only from the backend so the key stays private. Without a key, a built-in offline planner answers from TravelMate\'s own data.'],
          ].map(([Icon, t, x]) => (
            <div key={t} className="row" style={{ alignItems: 'flex-start' }}>
              <span className="icon-circle"><Icon size={18} /></span>
              <div><strong>{t}</strong><p className="small muted" style={{ margin: 0 }}>{x}</p></div>
            </div>
          ))}
        </div>
      </div>
      <section id="data" className="section-tight">
        <div className="card card-soft">
          <div className="row mb-1"><Database size={20} /><h3 style={{ margin: 0 }}>About our destination data</h3></div>
          <ul className="small muted" style={{ margin: 0, paddingLeft: 20 }}>
            <li>The catalogue is a curated, growing dataset of well-known places. It does not contain every attraction in India.</li>
            <li>Coordinates are approximate and marked as such. Navigation is handed to Google Maps, which searches by name.</li>
            <li>Daily budgets and activity costs are TravelMate estimates by tier and are always labelled “estimate”.</li>
            <li>Opening hours, entry fees and permit rules change often, so they are left empty unless verified - check official sources.</li>
            <li>Photos are loaded from each place's Wikipedia article (Wikimedia Commons) with credit; places without a photo get an illustrated card.</li>
            <li>Admins can correct or extend the data in bulk with CSV or JSON imports.</li>
          </ul>
        </div>
      </section>
      <div className="center section-tight"><Link to="/register" className="btn btn-primary btn-lg"><ShieldCheck size={18} /> Start your journal</Link></div>
    </div>
  );
}
