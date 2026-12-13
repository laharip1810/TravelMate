import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { LogIn, Mail, Lock } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import Brand from '../../components/layout/Brand';
import { Alert, Button } from '../../components/ui/primitives';
import WikiImage from '../../components/media/WikiImage';

const AUTH_TITLE = 'Alappuzha';

export default function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState({ email: '', password: '' });
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const user = await login(form.email, form.password);
      navigate(location.state?.from || (user.roles?.includes('ADMIN') ? '/admin' : '/app'), { replace: true });
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-page">
      <div className="auth-visual">
        <WikiImage title={AUTH_TITLE} name="India" eager bare />
        <div><Brand light /></div>
        <div>
          <h2>Welcome back, explorer.</h2>
          <p style={{ maxWidth: 420, opacity: 0.85 }}>Your itineraries, bookings and shared expenses are right where you left them.</p>
        </div>
      </div>
      <div className="auth-form">
        <form className="inner stack page-transition" onSubmit={submit} noValidate>
          <div>
            <h1>Log in</h1>
            <p className="muted">New to TravelMate? <Link to="/register" className="bold" style={{ color: 'var(--teal-600)' }}>Create an account</Link></p>
          </div>
          {error && <Alert tone="danger">{error}</Alert>}
          <div className="field">
            <label htmlFor="email">Email</label>
            <div className="input-icon"><Mail size={16} /><input id="email" className="input" type="email" autoComplete="email" required value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} /></div>
          </div>
          <div className="field">
            <label htmlFor="password">Password</label>
            <div className="input-icon"><Lock size={16} /><input id="password" className="input" type="password" autoComplete="current-password" required value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} /></div>
          </div>
          <Button type="submit" variant="primary" size="lg" icon={LogIn} loading={loading} block>Log in</Button>
          <Alert tone="info" title="Demo accounts (local seed data)">
            <div className="xs">Traveller: <code>demo@travelmate.com</code> / <code>Demo@123</code><br />Admin: <code>admin@travelmate.com</code> / <code>Admin@123</code></div>
            <div className="row mt-2">
              <button type="button" className="btn btn-sm btn-outline" onClick={() => setForm({ email: 'demo@travelmate.com', password: 'Demo@123' })}>Use traveller</button>
              <button type="button" className="btn btn-sm btn-outline" onClick={() => setForm({ email: 'admin@travelmate.com', password: 'Admin@123' })}>Use admin</button>
            </div>
          </Alert>
        </form>
      </div>
    </div>
  );
}
