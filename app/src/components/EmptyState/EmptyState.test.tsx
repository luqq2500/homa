import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { axe } from '@/test/axe';
import { EmptyState } from './EmptyState';

describe('EmptyState', () => {
  it('saysWhyItIsEmptyAndWhatToDoNext', async () => {
    const onClick = vi.fn();
    render(
      <EmptyState
        title="No reservations yet"
        description="Reserve a provider and it will appear here."
        action={{ label: 'Find a provider', onClick }}
      />,
    );

    expect(screen.getByRole('heading', { name: 'No reservations yet' })).toBeInTheDocument();
    expect(screen.getByText('Reserve a provider and it will appear here.')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Find a provider' }));
    expect(onClick).toHaveBeenCalledOnce();
  });

  it('needsNoActionOrDescription', () => {
    render(<EmptyState title="No requests" />);

    expect(screen.getByRole('heading', { name: 'No requests' })).toBeInTheDocument();
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });

  it('hasNoAccessibilityViolations', async () => {
    const { container } = render(<EmptyState title="No requests" description="New requests appear here." />);

    expect(await axe(container)).toHaveNoViolations();
  });
});
