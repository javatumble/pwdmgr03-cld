const { createClient, ApiError } = require('../../public/js/api.js');

// A fake fetch: answers come from a queue, and every call is recorded.
function fakeFetch(answers) {
  const calls = [];
  const fn = async (url, init) => {
    calls.push({ url, init });
    const a = answers.shift();
    return { ok: a.status >= 200 && a.status < 300, status: a.status, json: async () => a.body };
  };
  fn.calls = calls;
  return fn;
}

async function rejection(promise) {
  try { await promise; } catch (e) { return e; }
  throw new Error('expected the promise to be rejected');
}

const STATUS = { status: 200, body: { setup: true, loggedIn: true, csrfToken: 'tok-1' } };

describe('createClient: requests', () => {
  test('GET calls send no CSRF header and no body', async () => {
    const f = fakeFetch([{ status: 200, body: [] }]);
    await createClient({ fetch: f }).entries({ q: 'bank', category: 3 });
    expect(f.calls[0].url).toBe('/api/entries?q=bank&category=3');
    expect(f.calls[0].init.method).toBe('GET');
    expect(f.calls[0].init.headers['X-CSRF-Token']).toBeUndefined();
    expect(f.calls[0].init.body).toBeUndefined();
  });

  test('the first changing call asks for the token, then sends it in X-CSRF-Token', async () => {
    const f = fakeFetch([STATUS, { status: 200, body: { ok: true } }, { status: 200, body: { ok: true } }]);
    const api = createClient({ fetch: f });
    await api.createEntry({ title: 'A' });
    await api.deleteEntry(5);
    expect(f.calls).toHaveLength(3);                       // status + POST + DELETE (token fetched once)
    expect(f.calls[0].url).toBe('/api/auth/status');
    expect(f.calls[1].url).toBe('/api/entries');
    expect(f.calls[1].init.method).toBe('POST');
    expect(f.calls[1].init.headers['X-CSRF-Token']).toBe('tok-1');
    expect(f.calls[1].init.headers['Content-Type']).toBe('application/json');
    expect(f.calls[1].init.body).toBe('{"title":"A"}');
    expect(f.calls[2].init.method).toBe('DELETE');
    expect(f.calls[2].init.headers['X-CSRF-Token']).toBe('tok-1');
  });

  test('"none" means category=0 and "all" means no category parameter', async () => {
    const f = fakeFetch([{ status: 200, body: [] }, { status: 200, body: [] }]);
    const api = createClient({ fetch: f });
    await api.entries({ category: 'none' });
    await api.entries({ category: 'all' });
    expect(f.calls[0].url).toBe('/api/entries?category=0');
    expect(f.calls[1].url).toBe('/api/entries?');
  });

  test('exportUrl builds a download link', () => {
    const api = createClient({ fetch: fakeFetch([]) });
    expect(api.exportUrl('txt', 4)).toBe('/api/export?format=txt&category=4');
    expect(api.exportUrl('csv', 'all')).toBe('/api/export?format=csv');
    expect(api.exportUrl()).toBe('/api/export?format=csv');
  });

  test('importText sends text, format and skipDuplicates', async () => {
    const f = fakeFetch([STATUS, { status: 200, body: { imported: 2 } }]);
    const r = await createClient({ fetch: f }).importText('a,b', 'csv', false);
    expect(r.imported).toBe(2);
    expect(f.calls[1].init.body).toBe('{"text":"a,b","format":"csv","skipDuplicates":false}');
  });
});

describe('createClient: errors', () => {
  test('an error answer becomes an ApiError with message, status and field messages', async () => {
    const f = fakeFetch([STATUS, { status: 400, body: { error: 'Please fix the highlighted fields.', fields: { title: 'Enter a title.' } } }]);
    const err = await rejection(createClient({ fetch: f }).createEntry({ title: '' }));
    expect(err instanceof ApiError).toBe(true);
    expect(err.message).toBe('Please fix the highlighted fields.');
    expect(err.status).toBe(400);
    expect(err.fields.title).toBe('Enter a title.');
  });

  test('401 calls onUnauthorized, except for login where it just means a wrong password', async () => {
    let called = 0;
    const f = fakeFetch([
      { status: 401, body: { error: 'Please sign in.' } },
      STATUS,
      { status: 401, body: { error: 'Wrong username or password.' } },
    ]);
    const api = createClient({ fetch: f, onUnauthorized: () => { called++; } });
    const first = await rejection(api.entries());
    expect(first.status).toBe(401);
    expect(called).toBe(1);
    const second = await rejection(api.login('a', 'b'));
    expect(second.message).toBe('Wrong username or password.');
    expect(called).toBe(1);
  });

  test('after a 403 the token is fetched again on the next changing call', async () => {
    const f = fakeFetch([
      STATUS, { status: 403, body: { error: 'Missing or wrong security token.' } },
      { status: 200, body: { csrfToken: 'tok-2' } }, { status: 200, body: { ok: true } },
    ]);
    const api = createClient({ fetch: f });
    await rejection(api.deleteEntry(1));
    await api.deleteEntry(1);
    expect(f.calls[2].url).toBe('/api/auth/status');
    expect(f.calls[3].init.headers['X-CSRF-Token']).toBe('tok-2');
  });

  test('a body that is not JSON still gives a readable error', async () => {
    const f = async () => ({ ok: false, status: 502, json: async () => { throw new Error('not json'); } });
    const err = await rejection(createClient({ fetch: f }).entries());
    expect(err.message).toBe('Request failed (502).');
  });
});
