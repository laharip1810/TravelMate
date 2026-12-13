import { Link } from 'react-router-dom';
import { Bar, BarChart, CartesianGrid, Cell, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis, Legend } from 'recharts';
import { Users, Briefcase, MapPinned, Landmark, Ticket, Sparkles } from 'lucide-react';
import { adminApi } from '../../api';
import { useAsync } from '../../hooks/useAsync';
import { AnimatedNumber, ErrorState, Loading, StatCard } from '../../components/ui/primitives';
import { CHART_COLORS } from '../../utils/constants';
import { titleCase } from '../../utils/format';

export default function AdminDashboard() {
  const { data: d, loading, error, reload } = useAsync(() => adminApi.dashboard(), []);
  if (loading && !d) return <Loading />;
  if (error) return <ErrorState error={error} onRetry={reload} />;
  const bookingData = Object.entries(d.bookingStatuses).map(([k, v]) => ({ name: titleCase(k), value: v })).filter((x) => x.value > 0);
  const tripData = [['Planning', d.planningTrips], ['Upcoming', d.upcomingTrips], ['Ongoing', d.ongoingTrips], ['Completed', d.completedTrips], ['Cancelled', d.cancelledTrips]].map(([name, value]) => ({ name, value }));
  const thin = d.destinationsPerState.filter((s) => s.count < 5);

  return (
    <div className="stack">
      <div className="figure-row">
        <StatCard icon={Users} label="Travellers" value={<AnimatedNumber value={d.totalUsers} />} hint={`+${d.newUsersLast30Days} in 30 days`} />
        <StatCard icon={Briefcase} label="Trips" value={<AnimatedNumber value={d.totalTrips} />} />
        <StatCard icon={MapPinned} label="Destinations" value={<AnimatedNumber value={d.totalDestinations} />} hint={`${d.totalStates} states & UTs`} />
        <StatCard icon={Landmark} label="Attractions" value={<AnimatedNumber value={d.totalAttractions} />} hint={`${d.totalActivities} activities · ${d.totalHotels} stays`} />
        <StatCard icon={Ticket} label="Booking records" value={<AnimatedNumber value={d.totalBookingRecords} />} />
        <StatCard icon={Sparkles} label="AI conversations" value={<AnimatedNumber value={d.totalAiConversations} />} hint={`${d.totalReviews} reviews`} />
      </div>
      <div className="grid grid-2">
        <div className="card"><h3>Trips by status</h3><div style={{ height: 260 }}><ResponsiveContainer><BarChart data={tripData}><CartesianGrid strokeDasharray="3 3" stroke="#ece3d3" /><XAxis dataKey="name" tick={{ fontSize: 11 }} /><YAxis allowDecimals={false} /><Tooltip /><Bar dataKey="value" radius={[6, 6, 0, 0]}>{tripData.map((_, i) => <Cell key={i} fill={CHART_COLORS[i]} />)}</Bar></BarChart></ResponsiveContainer></div></div>
        <div className="card"><h3>Booking record statuses</h3><div style={{ height: 260 }}>{bookingData.length ? <ResponsiveContainer><PieChart><Pie data={bookingData} dataKey="value" nameKey="name" innerRadius={55} outerRadius={90}>{bookingData.map((_, i) => <Cell key={i} fill={CHART_COLORS[i]} />)}</Pie><Tooltip /><Legend /></PieChart></ResponsiveContainer> : <p className="muted small">No booking records yet.</p>}</div></div>
      </div>
      <div className="card">
        <div className="card-title"><h3>Coverage by state &amp; UT</h3><Link to="/admin/import" className="btn btn-sm">Import more data</Link></div>
        <div className="coverage-grid">
          {d.destinationsPerState.map((s) => (
            <div key={s.name} className={`coverage ${s.count < 5 ? 'low' : ''}`}><span>{s.name}</span><strong>{s.count}</strong></div>
          ))}
        </div>
        {thin.length > 0 && <p className="xs faint mt-1">{thin.length} regions have fewer than 5 destinations - good candidates for the next import.</p>}
      </div>
      <div className="card">
        <h3>Most planned destinations</h3>
        <div className="stack-sm">{d.popularDestinations.map((p, i) => (
          <div key={p.name} className="between"><span className="row"><span className="badge badge-gold">#{i + 1}</span> {p.name}</span><strong>{p.count} trip{p.count !== 1 ? 's' : ''}</strong></div>
        ))}{!d.popularDestinations.length && <p className="small muted">No trips yet.</p>}</div>
      </div>
    </div>
  );
}
