import { describe, expect, it } from 'vitest';
import { addDaysIso, duration, initials, money, percent, titleCase } from '../utils/format';
import { haversineKm } from '../utils/geo';
import { validateRegistration } from '../pages/public/Register';
import { validateTrip } from '../pages/app/TripFormPage';
import { customSplitError } from '../pages/app/Expenses';
import { moveItem } from '../pages/app/ItineraryPlanner';

describe('formatting helpers', () => {
  it('formats money with currency symbols and Indian grouping', () => {
    expect(money(8000, 'INR')).toBe('₹8,000');
    expect(money('123456.5', 'INR')).toBe('₹1,23,456.50');
    expect(money(14500, 'JPY')).toBe('¥14,500');
    expect(money(null, 'USD')).toBe('—');
  });
  it('handles durations, titles, initials and percentages', () => {
    expect(duration(135)).toBe('2h 15m');
    expect(duration(45)).toBe('45m');
    expect(titleCase('LOCAL_TRANSPORT')).toBe('Local Transport');
    expect(initials('Priya Sharma')).toBe('PS');
    expect(percent('83.5')).toBe('83.5%');
  });
  it('adds days to ISO dates across month boundaries', () => {
    expect(addDaysIso('2026-12-30', 3)).toBe('2027-01-02');
  });
  it('computes straight-line distance like the backend', () => {
    expect(Math.round(haversineKm(48.8566, 2.3522, 51.5074, -0.1278))).toBe(344);
  });
});

describe('form validation', () => {
  it('validates registration', () => {
    const errors = validateRegistration({ fullName: 'A', email: 'bad', password: 'short', confirm: 'x' });
    expect(errors).toHaveProperty('fullName');
    expect(errors).toHaveProperty('email');
    expect(errors).toHaveProperty('password');
    expect(errors).toHaveProperty('confirm');
    expect(validateRegistration({ fullName: 'Asha', email: 'a@b.co', password: 'Passw0rd', confirm: 'Passw0rd' })).toEqual({});
  });
  it('requires letters and numbers in passwords', () => {
    expect(validateRegistration({ fullName: 'Asha', email: 'a@b.co', password: 'onlyletters', confirm: 'onlyletters' }).password).toMatch(/letters and numbers/);
  });
  it('validates trip dates and destination', () => {
    const e = validateTrip({ name: '', destinationId: '', destinationName: '', startDate: '2027-01-10', endDate: '2027-01-05', travellerCount: 0, totalBudget: -1 });
    expect(Object.keys(e)).toEqual(expect.arrayContaining(['name', 'destinationName', 'endDate', 'travellerCount', 'totalBudget']));
    expect(validateTrip({ name: 'Goa', destinationId: 10, startDate: '2027-01-10', endDate: '2027-01-10', travellerCount: 2, totalBudget: 0 })).toEqual({});
  });
  it('checks that custom splits add up', () => {
    expect(customSplitError(8000, { 1: 2000, 2: 2000, 3: 4000 })).toBeNull();
    expect(customSplitError(8000, { 1: 2000 })).toMatch(/add up/);
  });
});

describe('itinerary reordering', () => {
  const days = [
    { dayNumber: 1, items: [{ id: 1, dayNumber: 1 }, { id: 2, dayNumber: 1 }] },
    { dayNumber: 2, items: [{ id: 3, dayNumber: 2 }] },
  ];
  it('reorders within a day', () => {
    const next = moveItem(days, 2, 1, 0);
    expect(next[0].items.map((i) => i.id)).toEqual([2, 1]);
  });
  it('moves items between days', () => {
    const next = moveItem(days, 1, 2, 1);
    expect(next[0].items.map((i) => i.id)).toEqual([2]);
    expect(next[1].items.map((i) => i.id)).toEqual([3, 1]);
    expect(next[1].items[1].dayNumber).toBe(2);
  });
  it('does not mutate the input', () => {
    moveItem(days, 1, 2, 0);
    expect(days[0].items).toHaveLength(2);
  });
});
