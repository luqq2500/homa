import createClient, { type Middleware } from 'openapi-fetch';
import type { paths } from '@/types/api';

/** The API answered, and the answer was not a success. Totals, costs and deadlines come from it, never from here. */
export class ApiError extends Error {
  readonly status: number;
  readonly body: unknown;

  constructor(status: number, body: unknown) {
    super(`The API answered ${status}`);
    this.name = 'ApiError';
    this.status = status;
    this.body = body;
  }
}

/** The API could not be reached: the device is offline, or the connection dropped. */
export class OfflineError extends Error {
  constructor(cause: unknown) {
    super('The API could not be reached', { cause });
    this.name = 'OfflineError';
  }
}

async function bodyOf(response: Response): Promise<unknown> {
  try {
    return await response.json();
  } catch {
    return undefined;
  }
}

/** Failures are thrown, so TanStack Query sees them as errors and every screen handles them the same way. */
const failuresAreErrors: Middleware = {
  async onResponse({ response }) {
    if (!response.ok) throw new ApiError(response.status, await bodyOf(response));
  },
  onError({ error }) {
    // Cancelling a request is not a failure.
    return error instanceof DOMException && error.name === 'AbortError' ? undefined : new OfflineError(error);
  },
};

export type ApiClient = ReturnType<typeof createApiClient>;

export function createApiClient(options: { baseUrl: string; fetch?: typeof globalThis.fetch }) {
  const client = createClient<paths>({ baseUrl: options.baseUrl, fetch: options.fetch });
  client.use(failuresAreErrors);
  return client;
}

/** The body of a successful answer. openapi-fetch types it as optional because some answers have none. */
export function bodyOfSuccess<T>(result: { data?: T }): T {
  if (result.data === undefined) throw new Error('The API answered without the body this call expects');
  return result.data;
}
