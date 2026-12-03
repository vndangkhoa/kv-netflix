import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import ExtensionsPage from './ExtensionsPage';

describe('ExtensionsPage', () => {
    beforeEach(() => {
        vi.restoreAllMocks();
    });

    it('renders connected scraper addons, warns when all OFF, and supports adding URL', async () => {
        let state = [
            {
                id: 1,
                name: 'KV Scraper',
                url: 'https://scraper.example.org',
                description: 'External JSON scraper',
                version: '1.0.0',
                source_count: 2,
                enabled: false,
                created_at: '',
                updated_at: '',
            },
        ];

        const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
            const url = typeof input === 'string' ? input : input.toString();
            const method = init?.method || 'GET';
            if (url === '/api/addons' && method === 'GET') {
                return new Response(JSON.stringify({ addons: state }), { status: 200 });
            }
            if (url === '/api/addons' && method === 'POST') {
                const body = JSON.parse(String(init?.body || '{}'));
                const added = {
                    id: 2,
                    name: 'Second Scraper',
                    url: 'https://' + body.url.replace(/^https?:\/\//, ''),
                    description: 'Added',
                    version: '1.0.0',
                    source_count: 1,
                    enabled: true,
                    created_at: '',
                    updated_at: '',
                };
                state = [...state, added];
                return new Response(JSON.stringify(added), { status: 201 });
            }
            return new Response('{}', { status: 404 });
        });
        vi.stubGlobal('fetch', fetchMock);

        render(
            <MemoryRouter>
                <ExtensionsPage />
            </MemoryRouter>
        );

        await waitFor(() => expect(screen.getByText('KV Scraper')).toBeTruthy());
        expect(screen.getByText(/All connected scraper addons are toggled OFF/i)).toBeTruthy();

        const input = screen.getByPlaceholderText('https://your-scraper.example.com');
        fireEvent.change(input, { target: { value: 'scraper2.example.org' } });
        fireEvent.click(screen.getByRole('button', { name: /Add Scraper URL/i }));

        await waitFor(() => expect(screen.getByText('Second Scraper')).toBeTruthy());
        expect(screen.getByRole('link', { name: /Browse Movies/i })).toBeTruthy();
    });
});
