import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render } from '@testing-library/react';
import type { ReactElement, ReactNode } from 'react';
import { ApiClientProvider } from '@/contexts/ApiClientContext';
import { I18nProvider, type Locale } from '@/i18n';
import { createApiClient, type ApiClient } from '@/services/ApiClient';

type Options = {
  locale?: Locale;
  /** Defaults to a client whose every request fails as offline: a test names the answers it needs. */
  api?: ApiClient;
};

/** A fresh query client per test, with no retries, so a failure shows at once. */
export function newQueryClient(): QueryClient {
  return new QueryClient({ defaultOptions: { queries: { retry: false } } });
}

export function renderWithProviders(ui: ReactElement, { locale = 'en', api }: Options = {}) {
  const client =
    api ?? createApiClient({ baseUrl: 'https://api.test', fetch: async () => Promise.reject(new TypeError('Failed to fetch')) });
  const queries = newQueryClient();
  const wrapper = ({ children }: { children: ReactNode }) => (
    <I18nProvider locale={locale}>
      <QueryClientProvider client={queries}>
        <ApiClientProvider client={client}>{children}</ApiClientProvider>
      </QueryClientProvider>
    </I18nProvider>
  );
  return render(ui, { wrapper });
}

/** A client that answers each request with the next response given. */
export function apiAnswering(...responses: Array<Response | Error>): ApiClient {
  const remaining = [...responses];
  return createApiClient({
    baseUrl: 'https://api.test',
    fetch: async () => {
      const next = remaining.length > 1 ? remaining.shift() : remaining[0];
      if (!next) throw new Error('apiAnswering needs at least one response');
      if (next instanceof Error) throw next;
      return next.clone();
    },
  });
}

export const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
