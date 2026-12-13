import { lazy, Suspense } from 'react';
import { Navigate, Route, Routes, useParams } from 'react-router-dom';
import PublicLayout from './components/layout/PublicLayout';
import AppLayout from './components/layout/AppLayout';
import { AdminRoute, GuestOnly, ProtectedRoute } from './components/layout/Guards';
import TripShell from './components/trips/TripShell';
import { Loading } from './components/ui/primitives';

// Public
const Landing = lazy(() => import('./pages/public/Landing'));
const Explore = lazy(() => import('./pages/public/Explore'));
const States = lazy(() => import('./pages/public/States'));
const StatePage = lazy(() => import('./pages/public/StatePage'));
const DestinationDetails = lazy(() => import('./pages/public/DestinationDetails'));
const Login = lazy(() => import('./pages/public/Login'));
const Register = lazy(() => import('./pages/public/Register'));
const About = lazy(() => import('./pages/public/About'));
const NotFound = lazy(() => import('./pages/public/NotFound'));
// Traveller
const Dashboard = lazy(() => import('./pages/app/Dashboard'));
const MyTrips = lazy(() => import('./pages/app/MyTrips'));
const TripFormPage = lazy(() => import('./pages/app/TripFormPage'));
const TripOverview = lazy(() => import('./pages/app/TripOverview'));
const ItineraryPlanner = lazy(() => import('./pages/app/ItineraryPlanner'));
const ActivityExplorer = lazy(() => import('./pages/app/ActivityExplorer'));
const Stays = lazy(() => import('./pages/app/Stays'));
const StayDetails = lazy(() => import('./pages/app/StayDetails'));
const Transport = lazy(() => import('./pages/app/Transport'));
const Bookings = lazy(() => import('./pages/app/Bookings'));
const TripBookings = lazy(() => import('./pages/app/TripBookings'));
const Budget = lazy(() => import('./pages/app/Budget'));
const Expenses = lazy(() => import('./pages/app/Expenses'));
const GroupMembers = lazy(() => import('./pages/app/GroupMembers'));
const ExpenseSplitting = lazy(() => import('./pages/app/ExpenseSplitting'));
const MapsHub = lazy(() => import('./pages/app/MapsHub'));
const TripMap = lazy(() => import('./pages/app/TripMap'));
const Assistant = lazy(() => import('./pages/app/Assistant'));
const Notifications = lazy(() => import('./pages/app/Notifications'));
const Saved = lazy(() => import('./pages/app/Saved'));
const Reviews = lazy(() => import('./pages/app/Reviews'));
const Profile = lazy(() => import('./pages/app/Profile'));
const Settings = lazy(() => import('./pages/app/Settings'));
const ItinerariesHub = lazy(() => import('./pages/app/Hubs').then((m) => ({ default: m.ItinerariesHub })));
const BudgetHub = lazy(() => import('./pages/app/Hubs').then((m) => ({ default: m.BudgetHub })));
const GroupHub = lazy(() => import('./pages/app/Hubs').then((m) => ({ default: m.GroupHub })));
// Admin
const AdminShell = lazy(() => import('./pages/admin/AdminShell'));
const AdminDashboard = lazy(() => import('./pages/admin/AdminDashboard'));
const AdminUsers = lazy(() => import('./pages/admin/AdminUsers'));
const AdminCatalog = lazy(() => import('./pages/admin/AdminCatalog'));
const AdminImport = lazy(() => import('./pages/admin/AdminImport'));
const AdminRates = lazy(() => import('./pages/admin/AdminRates'));
const AdminReviews = lazy(() => import('./pages/admin/AdminReviews'));
const AdminAnalytics = lazy(() => import('./pages/admin/AdminAnalytics'));

/** Old public links (/explore/:slug) keep working. */
function LegacyDestination() {
  const { slug } = useParams();
  return <Navigate to={`/destinations/${slug}`} replace />;
}

export default function App() {
  return (
    <Suspense fallback={<Loading />}>
      <Routes>
        <Route element={<PublicLayout />}>
          <Route index element={<Landing />} />
          <Route path="explore" element={<Explore />} />
          <Route path="explore/:slug" element={<LegacyDestination />} />
          <Route path="states" element={<States />} />
          <Route path="states/:slug" element={<StatePage />} />
          <Route path="destinations/:slug" element={<DestinationDetails />} />
          <Route path="about" element={<About />} />
        </Route>
        <Route path="login" element={<GuestOnly><Login /></GuestOnly>} />
        <Route path="register" element={<GuestOnly><Register /></GuestOnly>} />

        <Route element={<ProtectedRoute><AppLayout /></ProtectedRoute>}>
          <Route path="app" element={<Dashboard />} />
          <Route path="app/discover" element={<Explore inApp />} />
          <Route path="app/states" element={<States />} />
          <Route path="app/states/:slug" element={<StatePage />} />
          <Route path="app/destinations/:slug" element={<DestinationDetails />} />
          <Route path="app/trips" element={<MyTrips />} />
          <Route path="app/trips/new" element={<TripFormPage />} />
          <Route path="app/trips/:id/edit" element={<TripFormPage />} />
          <Route path="app/trips/:id" element={<TripShell />}>
            <Route index element={<TripOverview />} />
            <Route path="itinerary" element={<ItineraryPlanner />} />
            <Route path="bookings" element={<TripBookings />} />
            <Route path="budget" element={<Budget />} />
            <Route path="expenses" element={<Expenses />} />
            <Route path="split" element={<ExpenseSplitting />} />
            <Route path="group" element={<GroupMembers />} />
            <Route path="members" element={<Navigate to="../group" replace />} />
            <Route path="map" element={<TripMap />} />
          </Route>
          <Route path="app/itineraries" element={<ItinerariesHub />} />
          <Route path="app/maps" element={<MapsHub />} />
          <Route path="app/saved" element={<Saved />} />
          <Route path="app/budget" element={<BudgetHub />} />
          <Route path="app/group" element={<GroupHub />} />
          <Route path="app/assistant" element={<Assistant />} />
          <Route path="app/activities" element={<ActivityExplorer />} />
          <Route path="app/stays" element={<Stays />} />
          <Route path="app/stays/:id" element={<StayDetails />} />
          <Route path="app/transport" element={<Transport />} />
          <Route path="app/bookings" element={<Bookings />} />
          <Route path="app/notifications" element={<Notifications />} />
          <Route path="app/reviews" element={<Reviews />} />
          <Route path="app/profile" element={<Profile />} />
          <Route path="app/settings" element={<Settings />} />

          <Route path="admin" element={<AdminRoute><AdminShell /></AdminRoute>}>
            <Route index element={<AdminDashboard />} />
            <Route path="users" element={<AdminUsers />} />
            <Route path="catalog/:resource" element={<AdminCatalog />} />
            <Route path="import" element={<AdminImport />} />
            <Route path="rates" element={<AdminRates />} />
            <Route path="reviews" element={<AdminReviews />} />
            <Route path="analytics" element={<AdminAnalytics />} />
          </Route>
        </Route>

        <Route path="dashboard" element={<Navigate to="/app" replace />} />
        <Route path="home" element={<Navigate to="/" replace />} />
        <Route element={<PublicLayout />}>
          <Route path="*" element={<NotFound />} />
        </Route>
      </Routes>
    </Suspense>
  );
}
