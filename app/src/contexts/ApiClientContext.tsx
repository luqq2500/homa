import { createContext, useContext, type ReactNode } from 'react';
import type { ApiClient } from '@/services/ApiClient';

const ApiClientContext = createContext<ApiClient | null>(null);

/** Hands one ApiClient to every screen, so a test can give it a fake. */
export function ApiClientProvider({ client, children }: { client: ApiClient; children: ReactNode }) {
  return <ApiClientContext value={client}>{children}</ApiClientContext>;
}

export function useApiClient(): ApiClient {
  const client = useContext(ApiClientContext);
  if (!client) throw new Error('useApiClient needs an ApiClientProvider above it');
  return client;
}
