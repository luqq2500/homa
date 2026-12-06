import { describe, expect, it } from 'vitest';
import { ApiError, OfflineError, bodyOfSuccess, createApiClient } from './ApiClient';

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

describe('ApiClient', () => {
  it('givesTheTypedBodyOfASuccess', async () => {
    const api = createApiClient({ baseUrl: 'https://api.test', fetch: async () => json({ status: 'UP' }) });

    const { data } = await api.GET('/health');

    expect(data).toEqual({ status: 'UP' });
  });

  it('callsTheConfiguredApi', async () => {
    const urls: string[] = [];
    const api = createApiClient({
      baseUrl: 'https://api.test',
      fetch: async (request) => {
        urls.push((request as Request).url);
        return json({ status: 'UP' });
      },
    });

    await api.GET('/health');

    expect(urls).toEqual(['https://api.test/health']);
  });

  it('throwsAnApiErrorWithTheStatusAndBodyWhenTheApiRefuses', async () => {
    const api = createApiClient({ baseUrl: 'https://api.test', fetch: async () => json({ message: 'no' }, 422) });

    const failure = await api.GET('/health').catch((e: unknown) => e);

    expect(failure).toBeInstanceOf(ApiError);
    expect(failure).toMatchObject({ status: 422, body: { message: 'no' } });
  });

  it('keepsAnApiErrorEvenWhenTheBodyIsNotJson', async () => {
    const api = createApiClient({ baseUrl: 'https://api.test', fetch: async () => new Response('Bad gateway', { status: 502 }) });

    const failure = await api.GET('/health').catch((e: unknown) => e);

    expect(failure).toMatchObject({ status: 502, body: undefined });
  });

  it('throwsAnOfflineErrorWhenTheApiCannotBeReached', async () => {
    const api = createApiClient({
      baseUrl: 'https://api.test',
      fetch: async () => {
        throw new TypeError('Failed to fetch');
      },
    });

    await expect(api.GET('/health')).rejects.toBeInstanceOf(OfflineError);
  });

  it('doesNotCallACancelledRequestOffline', async () => {
    const api = createApiClient({
      baseUrl: 'https://api.test',
      fetch: async () => {
        throw new DOMException('cancelled', 'AbortError');
      },
    });

    await expect(api.GET('/health')).rejects.toMatchObject({ name: 'AbortError' });
  });

  it('givesTheBodyOfASuccessAndRefusesAnAnswerWithoutOne', () => {
    expect(bodyOfSuccess({ data: { status: 'UP' } })).toEqual({ status: 'UP' });
    expect(() => bodyOfSuccess({})).toThrow('without the body');
  });
});
