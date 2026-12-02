// Starts the fake backend and a small gateway made of the real proxy functions, then talks to it with fetch.
const http = require('http');
const { createApiProxy, sameOriginGuard, securityHeaders } = require('../../lib/proxy');
const { createClient } = require('../../public/js/api.js');
const { startFakeBackend } = require('../helpers/fake-backend');

// Same chain that server.js builds with Express: security headers -> same-origin guard -> proxy.
function startGateway(backendUrl) {
  const proxy = createApiProxy(backendUrl, { timeoutMs: 2000 });
  const server = http.createServer((req, res) => {
    securityHeaders(req, res, () => {
      if (!req.url.startsWith('/api')) { res.writeHead(404); return res.end('not found'); }
      sameOriginGuard(req, res, () => proxy(req, res));
    });
  });
  return new Promise((resolve) => {
    server.listen(0, '127.0.0.1', () => resolve({
      url: 'http://127.0.0.1:' + server.address().port,
      host: '127.0.0.1:' + server.address().port,
      close: () => new Promise((r) => server.close(r)),
    }));
  });
}

// fetch with a tiny cookie jar, like a browser
function browserFetch(base) {
  let cookie = '';
  return async (path, init) => {
    const headers = Object.assign({}, (init && init.headers) || {});
    if (cookie) headers.Cookie = cookie;
    const res = await fetch(base + path, Object.assign({}, init, { headers }));
    const set = res.headers.get('set-cookie');
    if (set) cookie = set.split(';')[0];
    return res;
  };
}

let backend;
let gateway;

beforeAll(async () => {
  backend = await startFakeBackend();
  gateway = await startGateway(backend.url);
});

afterAll(async () => {
  await gateway.close();
  await backend.close();
});

describe('proxy', () => {
  test('forwards a GET and passes the login cookie and the JSON body back', async () => {
    const res = await fetch(gateway.url + '/api/auth/status');
    expect(res.status).toBe(200);
    expect(res.headers.get('set-cookie')).toMatch(/JSESSIONID=/);
    const body = await res.json();
    expect(body.loggedIn).toBe(false);
    expect(body.csrfToken.length > 5).toBe(true);
  });

  test('passes the status code and error body of the backend through', async () => {
    const unauth = await fetch(gateway.url + '/api/entries');
    expect(unauth.status).toBe(401);
    expect((await unauth.json()).error).toBe('Please sign in.');
  });

  test('adds security headers to what it sends', async () => {
    const res = await fetch(gateway.url + '/api/auth/status');
    expect(res.headers.get('x-content-type-options')).toBe('nosniff');
    expect(res.headers.get('x-frame-options')).toBe('DENY');
    expect(res.headers.get('content-security-policy')).toContain("script-src 'self'");
    expect(res.headers.get('cache-control')).toBe('no-store');
  });

  test('answers 502 with a JSON message when the backend is not running', async () => {
    const dead = await startGateway('http://127.0.0.1:1'); // nothing listens on port 1
    const res = await fetch(dead.url + '/api/auth/status');
    expect(res.status).toBe(502);
    expect((await res.json()).error).toContain('not reachable');
    await dead.close();
  });
});

describe('same-origin guard', () => {
  test('refuses a POST that comes from another website, and the backend never sees it', async () => {
    const before = backend.requests.length;
    const res = await fetch(gateway.url + '/api/auth/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Origin: 'http://evil.example' },
      body: '{}',
    });
    expect(res.status).toBe(403);
    expect((await res.json()).error).toContain('Cross-site');
    expect(backend.requests.length).toBe(before);
  });

  test('lets a POST from the same site through', async () => {
    const res = await fetch(gateway.url + '/api/auth/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Origin: 'http://' + gateway.host },
      body: '{}',
    });
    expect(res.status).toBe(403); // reaches the backend, which refuses it for the missing CSRF token
    expect((await res.json()).error).toContain('security token');
  });

  test('does not block a GET that carries another Origin', async () => {
    const res = await fetch(gateway.url + '/api/auth/status', { headers: { Origin: 'http://evil.example' } });
    expect(res.status).toBe(200);
  });
});

describe('the API client through the proxy (a whole session)', () => {
  test('setup, create, search, edit, categories, export, import, logout', async () => {
    const browser = browserFetch(gateway.url);   // one cookie jar for the whole test, like one browser
    const api = createClient({ fetch: browser });

    let st = await api.status();
    expect(st.setup).toBe(false);

    // short password is refused with the backend's message
    let failure = null;
    try { await api.setup('admin', 'short'); } catch (e) { failure = e; }
    expect(failure.status).toBe(400);
    expect(failure.message).toContain('at least 8');

    st = await api.setup('admin', 'longenough1');
    expect(st.loggedIn).toBe(true);

    const cat = await api.addCategory('Banks');
    expect(cat.name).toBe('Banks');
    let dup = null;
    try { await api.addCategory('banks'); } catch (e) { dup = e; }
    expect(dup.message).toContain('already exists');

    await api.createEntry({ title: 'My Bank', username: 'me', password: 's3cret', categoryId: cat.id });
    let bad = null;
    try { await api.createEntry({ title: ' ' }); } catch (e) { bad = e; }
    expect(bad.fields.title).toBe('Enter a title.');

    let list = await api.entries({ q: 'BANK' });
    expect(list).toHaveLength(1);
    expect(list[0].categoryName).toBe('Banks');
    expect(list[0].password).toBe('s3cret');

    await api.updateEntry(list[0].id, { title: 'My Bank 2', categoryId: null });
    list = await api.entries({ category: 'none' });
    expect(list).toHaveLength(1);
    expect(list[0].title).toBe('My Bank 2');

    const cats = await api.categories();
    expect(cats.categories[0].entryCount).toBe(0);
    expect(cats.uncategorized).toBe(1);

    const result = await api.importText('Category,Title,Password\nEmail,Mail,pw1\n', 'csv', true);
    expect(result.imported).toBe(1);
    expect(result.categoriesCreated).toBe(1);

    // the export link works with the same cookie and keeps its download headers
    const file = await browser(api.exportUrl('csv'), {});
    expect(file.status).toBe(200);
    expect(file.headers.get('content-disposition')).toContain('attachment');
    expect(await file.text()).toContain('My Bank 2');

    // a different "browser" without the cookie is not signed in
    const stranger = await browserFetch(gateway.url)(api.exportUrl('csv'), {});
    expect(stranger.status).toBe(401);

    await api.logout();
    let after = null;
    try { await api.entries(); } catch (e) { after = e; }
    expect(after.status).toBe(401);
  });

  test('an unauthorized answer calls onUnauthorized', async () => {
    let redirected = 0;
    const api = createClient({ fetch: browserFetch(gateway.url), onUnauthorized: () => { redirected++; } });
    try { await api.entries(); } catch (e) { /* expected */ }
    expect(redirected).toBe(1);
  });
});
