import { act, renderHook } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { useOnlineStatus } from './useOnlineStatus';

function goes(state: 'online' | 'offline') {
  vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(state === 'online');
  act(() => {
    window.dispatchEvent(new Event(state));
  });
}

describe('useOnlineStatus', () => {
  afterEach(() => vi.restoreAllMocks());

  it('reportsWhetherTheDeviceIsOnline', () => {
    vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(true);

    const { result } = renderHook(() => useOnlineStatus());

    expect(result.current).toBe(true);
  });

  it('followsTheDeviceOffAndBackOn', () => {
    const { result } = renderHook(() => useOnlineStatus());

    goes('offline');
    expect(result.current).toBe(false);

    goes('online');
    expect(result.current).toBe(true);
  });
});
