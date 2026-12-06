import { onlineManager, useQuery } from '@tanstack/react-query';
import { act, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { EmptyState } from '@/components/EmptyState';
import { OfflineError } from '@/services/ApiClient';
import { renderWithProviders } from '@/test/render';
import { QueryState } from './QueryState';

type Answer = () => Promise<string[]>;

function Reservations({ answer, networkMode }: { answer: Answer; networkMode?: 'online' | 'always' }) {
  const query = useQuery({ queryKey: ['reservations'], queryFn: answer, networkMode });
  return (
    <QueryState
      query={query}
      isEmpty={(items) => items.length === 0}
      empty={<EmptyState title="No reservations yet" />}
    >
      {(items) => (
        <ul>
          {items.map((item) => (
            <li key={item}>{item}</li>
          ))}
        </ul>
      )}
    </QueryState>
  );
}

describe('QueryState', () => {
  it('showsLoadingWhileTheAnswerIsOnItsWay', () => {
    renderWithProviders(<Reservations answer={() => new Promise(() => {})} />);

    expect(screen.getByRole('status')).toHaveTextContent('Loading');
  });

  it('showsTheContentOnceTheAnswerArrives', async () => {
    renderWithProviders(<Reservations answer={async () => ['Saturday 10:00']} />);

    expect(await screen.findByRole('listitem')).toHaveTextContent('Saturday 10:00');
  });

  it('showsTheEmptyStateWhenThereIsNothingToShow', async () => {
    renderWithProviders(<Reservations answer={async () => []} />);

    expect(await screen.findByRole('heading', { name: 'No reservations yet' })).toBeInTheDocument();
  });

  it('showsAnErrorWithRetryAndRetriesOnRequest', async () => {
    const answer = vi.fn<Answer>().mockRejectedValueOnce(new Error('boom')).mockResolvedValue(['Saturday 10:00']);
    renderWithProviders(<Reservations answer={answer} />);

    await userEvent.click(await screen.findByRole('button', { name: 'Try again' }));

    expect(await screen.findByRole('listitem')).toHaveTextContent('Saturday 10:00');
    expect(answer).toHaveBeenCalledTimes(2);
  });

  it('showsTheOfflineStateWhenTheApiCannotBeReached', async () => {
    renderWithProviders(<Reservations answer={async () => Promise.reject(new OfflineError(null))} />);

    expect(await screen.findByRole('heading', { name: "You're offline" })).toBeInTheDocument();
  });

  it('showsTheOfflineStateWhileTheDeviceIsOfflineAndLoadsWhenItIsBack', async () => {
    onlineManager.setOnline(false);
    const answer = vi.fn<Answer>().mockResolvedValue(['Saturday 10:00']);
    renderWithProviders(<Reservations answer={answer} />);

    expect(await screen.findByRole('heading', { name: "You're offline" })).toBeInTheDocument();
    expect(answer).not.toHaveBeenCalled();

    act(() => onlineManager.setOnline(true));

    await waitFor(() => expect(screen.getByRole('listitem')).toHaveTextContent('Saturday 10:00'));
  });
});
