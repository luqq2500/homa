import { QueryClient } from '@tanstack/react-query';
import { ApiError } from './ApiClient';

/** Retry what may pass (the network, a busy server) but never a request the API refused as wrong. */
export function shouldRetry(failureCount: number, error: unknown): boolean {
  const refused = error instanceof ApiError && error.status < 500;
  return !refused && failureCount < 2;
}

export function createQueryClient(): QueryClient {
  return new QueryClient({ defaultOptions: { queries: { retry: shouldRetry, staleTime: 30_000 } } });
}
