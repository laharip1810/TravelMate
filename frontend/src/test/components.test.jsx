import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import Markdown from '../components/ui/Markdown';
import { Button, Progress, SmartImage } from '../components/ui/primitives';
import { ToastProvider } from '../context/ToastContext';

vi.mock('../api', () => ({
  bookingApi: { setStatus: vi.fn(), remove: vi.fn(), addToItinerary: vi.fn(), recordExpense: vi.fn() },
  userApi: { me: vi.fn() },
  authApi: { login: vi.fn(), register: vi.fn(), logout: vi.fn() },
  notificationApi: { unreadCount: vi.fn(() => Promise.resolve({ count: 3 })) },
  assistantApi: { suggestions: vi.fn(() => Promise.resolve({ questions: [] })), conversation: vi.fn(), chat: vi.fn() },
}));

import { bookingApi, authApi } from '../api';
import BookingList from '../components/booking/BookingList';
import WikiImage from '../components/media/WikiImage';
import { DestinationCard } from '../components/trips/Cards';
import { AuthProvider } from '../context/AuthContext';
import { ProtectedRoute, AdminRoute } from '../components/layout/Guards';
import Login from '../pages/public/Login';

beforeEach(() => {
  localStorage.clear();
  vi.clearAllMocks();
});

describe('UI primitives', () => {
  it('renders markdown safely without injecting HTML', () => {
    const { container } = render(<Markdown text={'### Day 1\n- **Morning**: Fort\n- Evening walk\n<script>alert(1)</script>'} />);
    expect(screen.getByText('Day 1').closest('h5')).not.toBeNull();
    expect(container.querySelectorAll('li')).toHaveLength(2);
    expect(container.querySelector('script')).toBeNull();
    expect(screen.getByText('Morning').tagName).toBe('STRONG');
  });
  it('clamps progress bars and flags overspending', () => {
    const { container } = render(<Progress value={130} />);
    expect(container.querySelector('.progress').className).toContain('over');
    expect(container.querySelector('span').style.width).toBe('100%');
  });
  it('shows a gradient fallback when an image fails', () => {
    render(<SmartImage src="https://example.invalid/x.jpg" alt="Goa" label="Goa" />);
    fireEvent.error(screen.getByAltText('Goa'));
    expect(screen.getByLabelText('Goa')).toHaveClass('img-fallback');
  });
  it('disables buttons while loading', () => {
    render(<Button loading>Save</Button>);
    expect(screen.getByRole('button')).toBeDisabled();
  });
});

describe('booking records (no payments)', () => {
  const rec = {
    id: 7, ownerId: 1, ownerName: 'Demo', tripId: 3, tripName: 'Goa Beach Escape', bookingType: 'TRAIN', status: 'CONFIRMED',
    title: 'Mumbai CSMT to Madgaon', providerName: 'IRCTC', providerUrl: 'https://www.irctc.co.in', referenceNumber: 'PNR 4521873690',
    fromLocation: 'Mumbai', toLocation: 'Madgaon', startAt: '2027-01-10T05:10:00', endAt: '2027-01-10T13:45:00', travellerCount: 4,
    amount: 4200, currency: 'INR', itineraryItemId: null, expenseId: null,
  };
  it('renders a ticket with reference, provider link and hand-offs, but no pay button', () => {
    render(<ToastProvider><MemoryRouter><BookingList bookings={[rec]} onEdit={() => {}} currentUserId={1} /></MemoryRouter></ToastProvider>);
    expect(screen.getByText('PNR 4521873690')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /provider/i })).toHaveAttribute('href', 'https://www.irctc.co.in');
    expect(screen.getByRole('button', { name: /add to itinerary/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /record as expense/i })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /pay/i })).toBeNull();
  });
  it('changes the status through the API', async () => {
    bookingApi.setStatus.mockResolvedValue({ ...rec, status: 'CANCELLED' });
    const onChanged = vi.fn();
    render(<ToastProvider><MemoryRouter><BookingList bookings={[rec]} onEdit={() => {}} onChanged={onChanged} currentUserId={1} /></MemoryRouter></ToastProvider>);
    fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'CANCELLED' } });
    await waitFor(() => expect(bookingApi.setStatus).toHaveBeenCalledWith(7, 'CANCELLED'));
    await waitFor(() => expect(onChanged).toHaveBeenCalled());
  });
  it('explains that deleting a record does not cancel with the provider', () => {
    render(<ToastProvider><MemoryRouter><BookingList bookings={[rec]} onEdit={() => {}} currentUserId={1} /></MemoryRouter></ToastProvider>);
    fireEvent.click(screen.getByLabelText('Delete'));
    expect(screen.getByText(/does not cancel anything with the provider/i)).toBeInTheDocument();
  });
  it('shows a helpful empty state', () => {
    render(<ToastProvider><MemoryRouter><BookingList bookings={[]} onEdit={() => {}} /></MemoryRouter></ToastProvider>);
    expect(screen.getByText('No booking records yet')).toBeInTheDocument();
  });
});

describe('destination imagery and cards', () => {
  it('uses an illustrated fallback when there is no photo title', () => {
    render(<WikiImage name="Ramappa Temple" category="Heritage" />);
    expect(screen.getByRole('img', { name: /ramappa temple illustration/i })).toBeInTheDocument();
  });
  it('labels budgets as estimates and links to the guide by slug', () => {
    const d = { id: 1, slug: 'hampi', name: 'Hampi', stateName: 'Karnataka', district: 'Vijayanagara', category: 'Heritage',
      bestSeason: 'Oct–Feb', recommendedDurationDays: 3, estimatedDailyBudget: 2000, currency: 'INR' };
    render(<MemoryRouter><DestinationCard d={d} /></MemoryRouter>);
    expect(screen.getByRole('link', { name: 'Hampi, Karnataka' })).toHaveAttribute('href', '/destinations/hampi');
    expect(screen.getByTitle('TravelMate estimate per person per day')).toHaveTextContent('₹2,000');
  });
  it('keeps signed-in users inside the app shell', () => {
    const d = { id: 1, slug: 'munnar', name: 'Munnar', stateName: 'Kerala', category: 'Hill Station', estimatedDailyBudget: 3500, currency: 'INR' };
    render(<MemoryRouter initialEntries={['/app/discover']}><Routes><Route path="/app/discover" element={<DestinationCard d={d} />} /></Routes></MemoryRouter>);
    expect(screen.getByRole('link', { name: 'Munnar, Kerala' })).toHaveAttribute('href', '/app/destinations/munnar');
  });
});

function renderWithRouter(ui, initial = '/') {
  return render(
    <ToastProvider>
      <AuthProvider>
        <MemoryRouter initialEntries={[initial]}>{ui}</MemoryRouter>
      </AuthProvider>
    </ToastProvider>,
  );
}

describe('protected navigation', () => {
  it('redirects anonymous users from protected pages to login', async () => {
    renderWithRouter(
      <Routes>
        <Route path="/dashboard" element={<ProtectedRoute><div>secret dashboard</div></ProtectedRoute>} />
        <Route path="/login" element={<div>login page</div>} />
      </Routes>, '/dashboard');
    expect(await screen.findByText('login page')).toBeInTheDocument();
    expect(screen.queryByText('secret dashboard')).toBeNull();
  });

  it('keeps non-admins out of admin pages', async () => {
    localStorage.setItem('travelmate.token', 'token');
    const { userApi } = await import('../api');
    userApi.me.mockResolvedValue({ id: 1, fullName: 'T', roles: ['TRAVELER'] });
    renderWithRouter(
      <Routes>
        <Route path="/admin" element={<AdminRoute><div>admin area</div></AdminRoute>} />
        <Route path="/app" element={<div>traveller dashboard</div>} />
      </Routes>, '/admin');
    expect(await screen.findByText('traveller dashboard')).toBeInTheDocument();
  });

  it('logs in through the form and navigates to the dashboard', async () => {
    authApi.login.mockResolvedValue({ token: 'jwt', user: { id: 2, fullName: 'Demo Traveller', roles: ['TRAVELER'] } });
    renderWithRouter(
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route path="/app" element={<div>welcome dashboard</div>} />
      </Routes>, '/login');
    fireEvent.change(await screen.findByLabelText('Email'), { target: { value: 'demo@travelmate.com' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'Demo@123' } });
    fireEvent.click(screen.getByRole('button', { name: /^log in$/i }));
    expect(await screen.findByText('welcome dashboard')).toBeInTheDocument();
    expect(authApi.login).toHaveBeenCalledWith({ email: 'demo@travelmate.com', password: 'Demo@123' });
    await waitFor(() => expect(localStorage.getItem('travelmate.token')).toBe('jwt'));
  });

  it('shows server errors on failed login', async () => {
    authApi.login.mockRejectedValue({ message: 'Invalid email or password' });
    renderWithRouter(<Routes><Route path="/login" element={<Login />} /></Routes>, '/login');
    fireEvent.change(await screen.findByLabelText('Email'), { target: { value: 'x@y.z' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'wrong' } });
    fireEvent.click(screen.getByRole('button', { name: /^log in$/i }));
    expect(await screen.findByText('Invalid email or password')).toBeInTheDocument();
  });
});
