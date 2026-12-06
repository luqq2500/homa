import '@/styles/global.css';
import { QueryClientProvider } from '@tanstack/react-query';
import type { AppProps } from 'next/app';
import { useState } from 'react';
import { API_URL } from '@/constants/config';
import { ApiClientProvider } from '@/contexts/ApiClientContext';
import { I18nProvider } from '@/i18n';
import { createApiClient } from '@/services/ApiClient';
import { createQueryClient } from '@/services/queryClient';

// The composition root: the one place that builds the services and hands them to the screens.
const api = createApiClient({ baseUrl: API_URL });

export default function App({ Component, pageProps }: AppProps) {
  const [queries] = useState(createQueryClient);
  return (
    <I18nProvider>
      <QueryClientProvider client={queries}>
        <ApiClientProvider client={api}>
          <Component {...pageProps} />
        </ApiClientProvider>
      </QueryClientProvider>
    </I18nProvider>
  );
}
