import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { axe } from '@/test/axe';
import { renderWithProviders } from '@/test/render';
import { OfflineState } from './OfflineState';

describe('OfflineState', () => {
  it('saysThePersonIsOfflineAndThatItWillLoadWhenTheyAreBack', () => {
    renderWithProviders(<OfflineState />);

    expect(screen.getByRole('status')).toHaveTextContent("You're offline");
    expect(screen.getByRole('status')).toHaveTextContent("when you're back online");
  });

  it('letsThePersonTryAgainNow', async () => {
    const onRetry = vi.fn();
    renderWithProviders(<OfflineState onRetry={onRetry} />);

    await userEvent.click(screen.getByRole('button', { name: 'Try again' }));

    expect(onRetry).toHaveBeenCalledOnce();
  });

  it('speaksBahasaMalaysiaWhenTheDeviceDoes', () => {
    renderWithProviders(<OfflineState />, { locale: 'ms' });

    expect(screen.getByRole('status')).toHaveTextContent('Anda di luar talian');
  });

  it('hasNoAccessibilityViolations', async () => {
    const { container } = renderWithProviders(<OfflineState onRetry={() => {}} />);

    expect(await axe(container)).toHaveNoViolations();
  });
});
