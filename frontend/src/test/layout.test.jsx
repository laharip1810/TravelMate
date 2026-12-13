import { describe, expect, it, vi } from 'vitest';
import { render, screen, fireEvent, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';

vi.mock('../api', () => ({
  notificationApi: { unreadCount: vi.fn(() => Promise.resolve({ count: 4 })) },
  userApi: { me: vi.fn(() => Promise.resolve({ id: 1, fullName: 'Demo Traveller', email: 'demo@travelmate.com', roles: ['TRAVELER'] })) },
  authApi: { logout: vi.fn() },
  assistantApi: { suggestions: vi.fn(() => Promise.resolve({ questions: ['Suggest five places to visit in Telangana'] })), conversation: vi.fn(), chat: vi.fn() },
}));

import AppLayout, { SECTIONS } from '../components/layout/AppLayout';
import { AuthProvider } from '../context/AuthContext';
import { ToastProvider } from '../context/ToastContext';

function renderApp(path = '/app') {
  localStorage.setItem('travelmate.token', 't');
  return render(
    <ToastProvider><AuthProvider>
      <MemoryRouter initialEntries={[path]}>
        <Routes><Route element={<AppLayout />}><Route path="/app/*" element={<div>journal content</div>} /></Route></Routes>
      </MemoryRouter>
    </AuthProvider></ToastProvider>,
  );
}

describe('signed-in shell (top navigation, not a sidebar)', () => {
  it('shows every travel section in the top navigation with correct links', async () => {
    renderApp();
    expect(await screen.findByText('journal content')).toBeInTheDocument();
    const nav = screen.getByRole('navigation', { name: 'Sections' });
    expect(within(nav).getByRole('link', { name: /discover/i })).toHaveAttribute('href', '/app/discover');
    expect(within(nav).getByRole('link', { name: /my trips/i })).toHaveAttribute('href', '/app/trips');
    expect(within(nav).getByRole('link', { name: /travelmate ai/i })).toHaveAttribute('href', '/app/assistant');
    expect(SECTIONS.map((s) => s.label)).toEqual(['Discover', 'My Trips', 'Itineraries', 'Maps', 'Saved Places', 'Budget & Expenses', 'Group Travel', 'TravelMate AI']);
    expect(document.querySelector('.sidebar')).toBeNull();
  });

  it('flags unread notifications and opens the mobile "More" sheet', async () => {
    renderApp();
    expect(await screen.findByLabelText('Notifications (4 unread)')).toBeInTheDocument();
    fireEvent.click(screen.getByLabelText('More sections'));
    const sheet = screen.getByRole('dialog', { name: 'More sections' });
    expect(within(sheet).getByRole('link', { name: /bookings/i })).toHaveAttribute('href', '/app/bookings');
  });

  it('opens the floating TravelMate AI concierge', async () => {
    renderApp();
    fireEvent.click(await screen.findByLabelText('Open TravelMate AI'));
    expect(await screen.findByRole('dialog', { name: /travelmate ai assistant/i })).toBeInTheDocument();
    expect(await screen.findByText(/places to visit in Telangana/)).toBeInTheDocument();
  });

  it('hides the floating assistant on the AI page itself', async () => {
    renderApp('/app/assistant');
    await screen.findByText('journal content');
    expect(screen.queryByLabelText('Open TravelMate AI')).toBeNull();
  });
});
