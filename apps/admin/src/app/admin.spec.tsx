import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { UsersPage } from './pages/UsersPage';
import { DashboardPage } from './pages/DashboardPage';
import { usersApi, dashboardApi, type ManagedUser } from './api';

vi.mock('@memex/auth-client', () => ({
  useAuth: () => ({ user: { id: 'me', email: 'me@x.test', displayName: 'Me', role: 'ADMIN' } }),
  apiFetchTo: vi.fn(),
  apiSend: vi.fn(),
}));

vi.mock('./api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('./api')>();
  return {
    ...actual,
    usersApi: { list: vi.fn(), setRole: vi.fn(), setDisabled: vi.fn(), audit: vi.fn() },
    dashboardApi: { overview: vi.fn() },
  };
});

const base: ManagedUser = {
  id: 'u2', email: 'ed@x.test', displayName: 'Ed', role: 'EDITOR', disabled: false,
  createdAt: '2026-11-01T00:00:00Z', lastLoginAt: null,
};
const me: ManagedUser = { ...base, id: 'me', email: 'me@x.test', displayName: 'Me', role: 'ADMIN' };

describe('UsersPage', () => {
  it('lists users and disables one', async () => {
    vi.mocked(usersApi.list).mockResolvedValue([me, base]);
    vi.mocked(usersApi.setDisabled).mockResolvedValue({ ...base, disabled: true });
    render(<MemoryRouter><UsersPage /></MemoryRouter>);
    expect(await screen.findByText('ed@x.test')).toBeInTheDocument();
    const buttons = screen.getAllByRole('button', { name: 'Disable' });
    expect(buttons[0]).toBeDisabled(); // cannot disable yourself
    await userEvent.click(buttons[1]);
    await waitFor(() => expect(usersApi.setDisabled).toHaveBeenCalledWith('u2', true));
    expect(await screen.findByRole('button', { name: 'Enable' })).toBeInTheDocument();
  });

  it('shows the server reason when a change is refused', async () => {
    vi.mocked(usersApi.list).mockResolvedValue([me, base]);
    vi.mocked(usersApi.setRole).mockRejectedValue(new Error('cannot demote the last active admin'));
    render(<MemoryRouter><UsersPage /></MemoryRouter>);
    await screen.findByText('ed@x.test');
    await userEvent.selectOptions(screen.getByLabelText('Role for me@x.test'), 'viewer');
    expect(await screen.findByRole('alert')).toHaveTextContent('cannot demote the last active admin');
  });

  it('filters by text', async () => {
    vi.mocked(usersApi.list).mockResolvedValue([me, base]);
    render(<MemoryRouter><UsersPage /></MemoryRouter>);
    await screen.findByText('ed@x.test');
    await userEvent.type(screen.getByLabelText('Filter users'), 'ed@');
    expect(screen.queryByText('me@x.test')).not.toBeInTheDocument();
  });
});

describe('DashboardPage', () => {
  it('renders stats and charts', async () => {
    vi.mocked(dashboardApi.overview).mockResolvedValue({
      days: 30,
      identity: {
        users: 5, usersByRole: { ADMIN: 1, EDITOR: 3, VIEWER: 1 }, disabledUsers: 1, documents: 12, spaces: 2,
        signupsByDay: [{ day: '2026-11-27', count: 2 }, { day: '2026-11-28', count: 3 }],
        documentsByDay: [{ day: '2026-11-28', count: 4 }], topAuthors: [{ name: 'Ed', documents: 9 }],
      },
      totalsByType: { LOGIN: 7, SEARCH: 3 },
      activity: [{ day: '2026-11-28', type: 'SEARCH', count: 3 }],
      activeUsersByDay: [{ day: '2026-11-28', count: 2 }],
    });
    render(<MemoryRouter><DashboardPage /></MemoryRouter>);
    expect(await screen.findByText('Signups per day (last 30 days)')).toBeInTheDocument();
    expect(screen.getByText('12')).toBeInTheDocument();
    expect(screen.getByText('Top authors')).toBeInTheDocument();
  });
});
