import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { UserPlus } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import Brand from '../../components/layout/Brand';
import { Alert, Button } from '../../components/ui/primitives';
import { ChipSelect, Input, Select } from '../../components/ui/Form';
import { CURRENCIES, INTERESTS, TRAVEL_STYLES } from '../../utils/constants';
import WikiImage from '../../components/media/WikiImage';
import { titleCase } from '../../utils/format';

export function validateRegistration(f) {
  const errors = {};
  if (!f.fullName || f.fullName.trim().length < 2) errors.fullName = 'Please enter your name';
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(f.email || '')) errors.email = 'Enter a valid email address';
  if (!f.password || f.password.length < 8) errors.password = 'At least 8 characters';
  else if (!/[A-Za-z]/.test(f.password) || !/\d/.test(f.password)) errors.password = 'Use letters and numbers';
  if (f.password !== f.confirm) errors.confirm = 'Passwords do not match';
  return errors;
}

const AUTH_TITLE = 'Hawa Mahal';

export default function Register() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ fullName: '', email: '', password: '', confirm: '', preferredCurrency: 'INR', travelStyle: 'BALANCED', interests: [] });
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [loading, setLoading] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    const v = validateRegistration(form);
    setErrors(v);
    if (Object.keys(v).length) return;
    setLoading(true);
    setServerError(null);
    try {
      const { confirm, ...body } = form;
      await register(body);
      navigate('/app', { replace: true });
    } catch (err) {
      setServerError(err.message);
      if (err.fieldErrors) setErrors(err.fieldErrors);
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
          <h2>Every great trip starts with a plan.</h2>
          <p style={{ maxWidth: 420, opacity: 0.85 }}>Join TravelMate to plan itineraries, book stays and split costs with friends.</p>
        </div>
      </div>
      <div className="auth-form">
        <form className="inner stack page-transition" onSubmit={submit} noValidate>
          <div>
            <h1>Create your account</h1>
            <p className="muted">Already have one? <Link to="/login" className="bold" style={{ color: 'var(--teal-600)' }}>Log in</Link></p>
          </div>
          {serverError && <Alert tone="danger">{serverError}</Alert>}
          <Input label="Full name" value={form.fullName} onChange={set('fullName')} error={errors.fullName} autoComplete="name" />
          <Input label="Email" type="email" value={form.email} onChange={set('email')} error={errors.email} autoComplete="email" />
          <div className="form-grid">
            <Input label="Password" type="password" value={form.password} onChange={set('password')} error={errors.password} autoComplete="new-password" />
            <Input label="Confirm password" type="password" value={form.confirm} onChange={set('confirm')} error={errors.confirm} autoComplete="new-password" />
            <Select label="Preferred currency" value={form.preferredCurrency} onChange={set('preferredCurrency')} options={CURRENCIES} />
            <Select label="Travel style" value={form.travelStyle} onChange={set('travelStyle')} options={TRAVEL_STYLES} />
          </div>
          <div className="field">
            <span className="label">Interests</span>
            <ChipSelect options={INTERESTS} value={form.interests} onChange={(interests) => setForm({ ...form, interests })} format={titleCase} />
          </div>
          <Button type="submit" variant="primary" size="lg" icon={UserPlus} loading={loading} block>Create account</Button>
        </form>
      </div>
    </div>
  );
}
