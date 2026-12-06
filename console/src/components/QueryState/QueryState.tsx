import type { UseQueryResult } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import { ErrorState } from '@/components/ErrorState';
import { LoadingState } from '@/components/LoadingState';
import { OfflineState } from '@/components/OfflineState';
import { OfflineError } from '@/services/ApiClient';

type Props<T> = {
  query: UseQueryResult<T>;
  children: (data: T) => ReactNode;
} & (
  | { isEmpty?: undefined; empty?: undefined }
  // When the loaded data has nothing to show, the screen's own empty state, in its own words, replaces its content.
  | { isEmpty: (data: T) => boolean; empty: ReactNode }
);

/**
 * Every data screen shows its loading, error, offline and empty states the same way (plan §4.4): this puts the right
 * one on screen for a query, and the screen only draws its content.
 */
export function QueryState<T>({ query, isEmpty, empty, children }: Props<T>) {
  const retry = () => void query.refetch();

  if (query.isPending) {
    // TanStack Query pauses a request while the device is offline and starts it when the connection returns.
    return query.fetchStatus === 'paused' ? <OfflineState /> : <LoadingState />;
  }
  if (query.isError) {
    return query.error instanceof OfflineError ? <OfflineState onRetry={retry} /> : <ErrorState onRetry={retry} />;
  }
  if (isEmpty?.(query.data)) {
    return <>{empty}</>;
  }
  return <>{children(query.data)}</>;
}
