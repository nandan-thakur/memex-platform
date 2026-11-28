import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { CataloguePage } from './pages/CataloguePage';
import { HistoryPanel } from './pages/HistoryPanel';
import { documentsApi, spacesApi, type MemexDocument } from './documents';
import { versionsApi, type VersionDetail, type VersionSummary } from './versions';
import { askStream } from './ai';

vi.mock('./api', () => ({
  getAccessToken: () => 'test-token',
  logout: vi.fn().mockResolvedValue(undefined),
}));

vi.mock('./auth', () => ({
  useAuth: () => ({
    user: { id: 'u1', email: 'ed@memex.test', displayName: 'Ed', role: 'EDITOR' },
    setUser: vi.fn(),
  }),
}));

vi.mock('./theme', () => ({
  useTheme: () => ({ theme: 'light', toggle: vi.fn() }),
}));

vi.mock('./documents', async (importOriginal) => {
  const actual = await importOriginal<typeof import('./documents')>();
  return {
    ...actual,
    documentsApi: { ...actual.documentsApi, list: vi.fn(), create: vi.fn(), remove: vi.fn() },
    spacesApi: { ...actual.spacesApi, list: vi.fn(), create: vi.fn() },
  };
});

vi.mock('./versions', () => ({
  versionsApi: { list: vi.fn(), detail: vi.fn(), record: vi.fn() },
}));

const noop = () => undefined;

const doc = (over: Partial<MemexDocument>): MemexDocument => ({
  id: 'd1',
  title: 'Product notes',
  contentJson: '{}',
  contentText: 'Roadmap and launch checklist for the release',
  spaceId: null,
  ownerName: 'Ed',
  ownerId: 'u1',
  version: 3,
  createdAt: new Date().toISOString(),
  updatedAt: new Date().toISOString(),
  ...over,
});

describe('CataloguePage', () => {
  it('renders one row per document with title, snippet and owner', async () => {
    vi.mocked(documentsApi.list).mockResolvedValue([
      doc({ id: 'd1', title: 'Product notes' }),
      doc({ id: 'd2', title: 'Reading list', contentText: '' }),
    ]);
    vi.mocked(spacesApi.list).mockResolvedValue([
      { id: 's1', name: 'Work', ownerName: 'Ed', createdAt: new Date().toISOString() },
    ]);

    render(<MemoryRouter><CataloguePage /></MemoryRouter>);

    expect(await screen.findByText('Product notes')).toBeInTheDocument();
    expect(screen.getByText('Reading list')).toBeInTheDocument();
    // empty documents show the placeholder snippet
    expect(screen.getByText('Empty document')).toBeInTheDocument();
    // space filter appears in the sidebar
    expect(screen.getByRole('button', { name: 'Work' })).toBeInTheDocument();
    expect(screen.getAllByText('Ed').length).toBeGreaterThan(0);
  });

  it('shows the empty state when there are no documents', async () => {
    vi.mocked(documentsApi.list).mockResolvedValue([]);
    vi.mocked(spacesApi.list).mockResolvedValue([]);

    render(<MemoryRouter><CataloguePage /></MemoryRouter>);

    expect(await screen.findByText(/No documents yet/)).toBeInTheDocument();
  });
});

describe('HistoryPanel', () => {
  const summaries: VersionSummary[] = [
    { versionNo: 2, title: 'Doc', authorName: 'Ed', createdAt: new Date().toISOString(), snapshot: false, added: 1, removed: 1 },
    { versionNo: 1, title: 'Doc', authorName: 'Ed', createdAt: new Date().toISOString(), snapshot: true, added: 2, removed: 0 },
  ];

  it('lists versions and renders the diff ops of the selected one', async () => {
    vi.mocked(versionsApi.list).mockResolvedValue(summaries);
    const detail: VersionDetail = {
      ...summaries[0],
      contentText: 'intro\nnew line\noutro',
      opsVsPrevious: [
        { t: '=', s: 'intro' },
        { t: '-', s: 'old line' },
        { t: '+', s: 'new line' },
        { t: '=', s: 'outro' },
      ],
    };
    vi.mocked(versionsApi.detail).mockResolvedValue(detail);

    render(<HistoryPanel documentId="d1" onClose={noop} onRestore={noop} />);

    const row = await screen.findByRole('button', { name: /v2/ });
    expect(row).toHaveTextContent('+1');
    expect(row).toHaveTextContent('-1');

    await userEvent.click(row);
    await waitFor(() => expect(document.querySelector('.diff-add')).toBeInTheDocument());
    const diffView = document.querySelector('.diff-view');
    expect(diffView?.querySelector('.diff-add')).toHaveTextContent('+ new line');
    expect(diffView?.querySelector('.diff-del')).toHaveTextContent('- old line');
    // unchanged context lines are not rendered in the diff view
    expect(diffView).not.toHaveTextContent('intro');
    // restore hands the historical text back to the editor
    expect(screen.getByRole('button', { name: 'Restore' })).toBeInTheDocument();
  });

  it('says so when a version changed only the title', async () => {
    vi.mocked(versionsApi.list).mockResolvedValue(summaries);
    vi.mocked(versionsApi.detail).mockResolvedValue({
      ...summaries[0],
      contentText: 'same',
      opsVsPrevious: [{ t: '=', s: 'same' }],
    });

    render(<HistoryPanel documentId="d1" onClose={noop} onRestore={noop} />);
    await userEvent.click(await screen.findByRole('button', { name: /v2/ }));
    expect(await screen.findByText('No content change in this version.')).toBeInTheDocument();
  });
});

describe('askStream SSE parsing', () => {
  function sseResponse(chunks: string[]) {
    const encoder = new TextEncoder();
    return {
      ok: true,
      status: 200,
      body: {
        getReader: () => {
          let i = 0;
          return {
            read: () =>
              Promise.resolve(
                i < chunks.length
                  ? { done: false, value: encoder.encode(chunks[i++]) }
                  : { done: true, value: undefined },
              ),
          };
        },
      },
    };
  }

  it('dispatches sources, tokens and done in order, across chunk boundaries', async () => {
    // split mid-event and mid-UTF8-safe text to exercise the buffer logic
    const payload = [
      'event: sources\ndata: [{"n":1,"documentId":"d1","title":"Doc","snippet":"snip"}]\n\nevent: tok',
      'en\ndata: "Hello "\n\nevent: token\ndata: "world"\n\nevent: done\nda',
      'ta: {"provider":"dev-extractive"}\n\n',
    ];
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(sseResponse(payload)));

    const events: string[] = [];
    await new Promise<void>((resolve) => {
      askStream('q', {
        onSources: (s) => events.push(`sources:${s[0].title}`),
        onToken: (t) => events.push(`token:${t}`),
        onDone: (p) => { events.push(`done:${p}`); resolve(); },
        onError: (m) => { events.push(`error:${m}`); resolve(); },
      });
    });

    expect(events).toEqual(['sources:Doc', 'token:Hello ', 'token:world', 'done:dev-extractive']);
    vi.unstubAllGlobals();
  });

  it('reports a non-OK response as an error', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ ok: false, status: 502, body: null }));
    const errors: string[] = [];
    await askStream('q', {
      onSources: vi.fn(), onToken: vi.fn(), onDone: vi.fn(),
      onError: (m) => errors.push(m),
    });
    expect(errors).toEqual(['Ask failed (502)']);
    vi.unstubAllGlobals();
  });
});
