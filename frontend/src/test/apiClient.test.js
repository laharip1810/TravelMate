import { describe, expect, it } from 'vitest';
import client, { tokenStore } from '../api/client';

describe('API client', () => {
  it('attaches the JWT and normalises backend errors', async () => {
    tokenStore.set('abc123');
    let seenAuth;
    const adapter = async (config) => {
      seenAuth = config.headers.Authorization;
      const error = new Error('fail');
      error.config = config;
      error.response = { status: 400, data: { code: 'VALIDATION_FAILED', message: 'Validation failed', fieldErrors: { name: 'required' } }, config, headers: {} };
      throw error;
    };
    await expect(client.get('/api/trips', { adapter })).rejects.toEqual({
      status: 400, code: 'VALIDATION_FAILED', message: 'Validation failed', fieldErrors: { name: 'required' },
    });
    expect(seenAuth).toBe('Bearer abc123');
    tokenStore.set(null);
  });

  it('reports a friendly message when the backend is unreachable', async () => {
    const adapter = async (config) => { const e = new Error('Network Error'); e.config = config; throw e; };
    await expect(client.get('/api/x', { adapter })).rejects.toMatchObject({ status: 0, code: 'NETWORK_ERROR' });
  });
});
