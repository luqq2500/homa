import { describe, expect, it } from 'vitest';
import { ApiError, OfflineError } from './ApiClient';
import { shouldRetry } from './queryClient';

describe('shouldRetry', () => {
  it('retriesWhenTheNetworkFails', () => {
    expect(shouldRetry(0, new OfflineError(new TypeError('Failed to fetch')))).toBe(true);
  });

  it('retriesWhenTheServerFails', () => {
    expect(shouldRetry(0, new ApiError(503, undefined))).toBe(true);
  });

  it('neverRetriesARequestTheApiRefusedAsWrong', () => {
    expect(shouldRetry(0, new ApiError(422, undefined))).toBe(false);
    expect(shouldRetry(0, new ApiError(404, undefined))).toBe(false);
  });

  it('givesUpAfterTwoRetries', () => {
    expect(shouldRetry(1, new OfflineError(null))).toBe(true);
    expect(shouldRetry(2, new OfflineError(null))).toBe(false);
  });
});
