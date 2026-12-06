import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { axe } from '@/test/axe';
import { renderWithProviders } from '@/test/render';
import { ErrorState } from './ErrorState';

describe('ErrorState', () => {
  it('saysWhatWentWrongInPlainWords', () => {
    renderWithProviders(<ErrorState />);

    expect(screen.getByRole('alert')).toHaveTextContent('Something went wrong');
    expect(screen.getByRole('alert')).toHaveTextContent("We couldn't load this");
  });

  it('letsThePersonTryAgain', async () => {
    const onRetry = vi.fn();
    renderWithProviders(<ErrorState onRetry={onRetry} />);

    await userEvent.click(screen.getByRole('button', { name: 'Try again' }));

    expect(onRetry).toHaveBeenCalledOnce();
  });

  it('offersNoRetryWhenThereIsNothingToRetry', () => {
    renderWithProviders(<ErrorState />);

    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });

  it('speaksBahasaMalaysiaWhenTheDeviceDoes', () => {
    renderWithProviders(<ErrorState onRetry={() => {}} />, { locale: 'ms' });

    expect(screen.getByRole('button', { name: 'Cuba lagi' })).toBeInTheDocument();
  });

  it('hasNoAccessibilityViolations', async () => {
    const { container } = renderWithProviders(<ErrorState onRetry={() => {}} />);

    expect(await axe(container)).toHaveNoViolations();
  });
});
