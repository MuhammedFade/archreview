import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError, api, request, setToken } from '../lib/api';

function respond(status, body, type = 'application/json') {
  return vi.fn().mockResolvedValue({
    ok: status >= 200 && status < 300,
    status,
    headers: { get: () => type },
    json: async () => body,
  });
}

afterEach(() => {
  vi.unstubAllGlobals();
  setToken(null);
});

describe('api client', () => {
  it('sends the bearer token and JSON body', async () => {
    const fetchMock = respond(200, { id: 7 });
    vi.stubGlobal('fetch', fetchMock);
    setToken('abc');
    await api.createRequest({ title: 'x' });
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe('/api/requests');
    expect(init.method).toBe('POST');
    expect(init.headers.Authorization).toBe('Bearer abc');
    expect(JSON.parse(init.body)).toEqual({ title: 'x' });
  });

  it('builds repeated query params and drops empty ones', async () => {
    const fetchMock = respond(200, { items: [] });
    vi.stubGlobal('fetch', fetchMock);
    await api.listRequests({ status: ['DRAFT', 'APPROVED'], q: '', assignedToMe: false, page: 0 });
    expect(fetchMock.mock.calls[0][0]).toBe('/api/requests?status=DRAFT&status=APPROVED&page=0');
  });

  it('turns problem details into an ApiError with reasons and field errors', async () => {
    vi.stubGlobal('fetch', respond(409, { detail: "This request can't be approved yet.", reasons: ['2 items left'] }));
    const error = await request('/api/x').catch((e) => e);
    expect(error).toBeInstanceOf(ApiError);
    expect(error.status).toBe(409);
    expect(error.message).toBe("This request can't be approved yet.");
    expect(error.reasons).toEqual(['2 items left']);
  });

  it('reports a network failure in plain words', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')));
    await expect(request('/api/x')).rejects.toThrow("Can't reach the server");
  });
});
