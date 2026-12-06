import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { axe } from '@/test/axe';
import { apiAnswering, json, renderWithProviders } from '@/test/render';
import Home from './index.page';

describe('Home (the build reaches the API)', () => {
  it('showsLoadingWhileTheApiAnswers', () => {
    const neverAnswers = apiAnswering(new Response());
    vi.spyOn(globalThis, 'fetch');
    renderWithProviders(<Home />, { api: neverAnswers });

    expect(screen.getByRole('heading', { level: 1, name: 'Homa' })).toBeInTheDocument();
    expect(screen.getByRole('status')).toHaveTextContent('Loading');
  });

  it('saysTheApiIsUpWhenItReportsUp', async () => {
    renderWithProviders(<Home />, { api: apiAnswering(json({ status: 'UP' })) });

    expect(await screen.findByText('The API is up.')).toBeInTheDocument();
  });

  it('speaksBahasaMalaysiaWhenTheDeviceDoes', async () => {
    renderWithProviders(<Home />, { api: apiAnswering(json({ status: 'UP' })), locale: 'ms' });

    expect(await screen.findByText('API sedia digunakan.')).toBeInTheDocument();
  });

  it('reportsWhateverElseTheApiSays', async () => {
    renderWithProviders(<Home />, { api: apiAnswering(json({ status: 'DEGRADED' })) });

    expect(await screen.findByText('Status reported: DEGRADED')).toBeInTheDocument();
  });

  it('showsAnErrorWithRetryWhenTheApiFails', async () => {
    renderWithProviders(<Home />, { api: apiAnswering(json({}, 500), json({ status: 'UP' })) });

    await userEvent.click(await screen.findByRole('button', { name: 'Try again' }));

    expect(await screen.findByText('The API is up.')).toBeInTheDocument();
  });

  it('showsOfflineWhenTheApiCannotBeReached', async () => {
    renderWithProviders(<Home />, { api: apiAnswering(new TypeError('Failed to fetch')) });

    expect(await screen.findByRole('heading', { name: "You're offline" })).toBeInTheDocument();
  });

  it('hasNoAccessibilityViolationsOnceTheApiAnswers', async () => {
    const { container } = renderWithProviders(<Home />, { api: apiAnswering(json({ status: 'UP' })) });
    await screen.findByText('The API is up.');

    expect(await axe(container)).toHaveNoViolations();
  });
});
