import { useQuery } from '@tanstack/react-query';
import Head from 'next/head';
import { QueryState } from '@/components/QueryState';
import { useApiClient } from '@/contexts/ApiClientContext';
import { useI18n } from '@/i18n';
import { bodyOfSuccess } from '@/services/ApiClient';
import styles from './index.module.css';

/** Phase 0: proves this build reaches the API. Slice 2 replaces it with search. */
export default function Home() {
  const { t } = useI18n();
  const api = useApiClient();
  const health = useQuery({
    queryKey: ['health'],
    queryFn: ({ signal }) => api.GET('/health', { signal }).then(bodyOfSuccess),
  });

  return (
    <main className={styles.page}>
      <Head>
        <title>{t('app.name')}</title>
      </Head>
      <h1>{t('app.name')}</h1>
      <QueryState query={health}>
        {({ status }) => <p role="status">{status === 'UP' ? t('status.up') : t('status.reported', { status })}</p>}
      </QueryState>
    </main>
  );
}
