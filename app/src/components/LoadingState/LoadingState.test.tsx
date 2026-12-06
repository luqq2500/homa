import { screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { axe } from '@/test/axe';
import { renderWithProviders } from '@/test/render';
import { LoadingState } from './LoadingState';

describe('LoadingState', () => {
  it('tellsAssistiveTechnologyThatWorkIsHappening', () => {
    renderWithProviders(<LoadingState />);

    expect(screen.getByRole('status')).toHaveAccessibleName('');
    expect(screen.getByRole('status')).toHaveTextContent('Loading');
    expect(screen.getByRole('status')).toHaveAttribute('aria-busy', 'true');
  });

  it('speaksBahasaMalaysiaWhenTheDeviceDoes', () => {
    renderWithProviders(<LoadingState />, { locale: 'ms' });

    expect(screen.getByRole('status')).toHaveTextContent('Memuatkan');
  });

  it('hasNoAccessibilityViolations', async () => {
    const { container } = renderWithProviders(<LoadingState />);

    expect(await axe(container)).toHaveNoViolations();
  });
});
