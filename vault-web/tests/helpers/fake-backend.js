'use strict';
// A small in-memory stand-in for the Spring backend. It follows the same API contract, so the frontend
// can be tested without Java. It is NOT the real thing: CSV parsing here is deliberately simple.

const http = require('http');
const crypto = require('crypto');

function startFakeBackend() {
  const sessions = new Map(); // sessionId -> { csrf, user }
  let account = null;
  let nextId = 1;
  let entries = [];
  let categories = [];
  const failures = {};
  const requests = [];        // every request seen, so tests can check what the proxy forwarded

  const json = (res, status, body, extraHeaders) => {
    res.writeHead(status, Object.assign({ 'Content-Type': 'application/json;charset=UTF-8' }, extraHeaders || {}));
    res.end(JSON.stringify(body));
  };
  const catName = (id) => (categories.find((c) => c.id === id) || {}).name || null;
  const view = (e) => Object.assign({}, e, { categoryName: e.categoryId ? catName(e.categoryId) : null });
  const counts = () => categories.map((c) => ({
    id: c.id, name: c.name, entryCount: entries.filter((e) => e.categoryId === c.id).length,
  }));

  function readBody(req) {
    return new Promise((resolve) => {
      let data = '';
      req.on('data', (c) => { data += c; });
      req.on('end', () => { try { resolve(data ? JSON.parse(data) : {}); } catch (e) { resolve(null); } });
    });
  }

  function csvLine(e) {
    const esc = (v) => (/[",\n]/.test(v || '') ? '"' + String(v).replace(/"/g, '""') + '"' : (v || ''));
    return [catName(e.categoryId) || 'Uncategorized', e.title, e.url, e.username, e.password, e.notes].map(esc).join(',');
  }

  const server = http.createServer(async (req, res) => {
    const url = new URL(req.url, 'http://x');
    requests.push({ method: req.method, path: url.pathname + url.search, headers: req.headers });

    // --- session handling, like Jetty/Tomcat ---
    const cookie = (req.headers.cookie || '').match(/JSESSIONID=([^;]+)/);
    let sid = cookie && cookie[1];
    let setCookie;
    if (!sid || !sessions.has(sid)) {
      sid = crypto.randomBytes(8).toString('hex');
      sessions.set(sid, { csrf: crypto.randomBytes(12).toString('hex'), user: null });
      setCookie = { 'Set-Cookie': 'JSESSIONID=' + sid + '; Path=/; HttpOnly' };
    }
    const session = sessions.get(sid);
    const send = (status, body) => json(res, status, body, setCookie);
    const statusBody = () => ({
      setup: !!account, loggedIn: !!session.user, username: session.user,
      minPasswordLength: 8, csrfToken: session.csrf,
    });

    const publicPaths = ['/api/auth/status', '/api/auth/setup', '/api/auth/login'];
    if (req.method !== 'GET' && req.method !== 'HEAD' && req.headers['x-csrf-token'] !== session.csrf) {
      return send(403, { error: 'Missing or wrong security token. Reload the page and try again.' });
    }
    if (!session.user && publicPaths.indexOf(url.pathname) < 0) return send(401, { error: 'Please sign in.' });

    const body = ['POST', 'PUT'].indexOf(req.method) >= 0 ? await readBody(req) : {};
    if (body === null) return send(400, { error: 'The request is not valid.' });
    const p = url.pathname;
    let m;

    if (p === '/api/auth/status') return send(200, statusBody());
    if (p === '/api/auth/setup') {
      if (account) return send(400, { error: 'The account has already been created.' });
      if (!body.password || body.password.length < 8) return send(400, { error: 'The password must be at least 8 characters long.' });
      account = { username: body.username, password: body.password };
      session.user = body.username;
      return send(200, statusBody());
    }
    if (p === '/api/auth/login') {
      const key = 'ip';
      if ((failures[key] || 0) >= 5) return send(429, { error: 'Too many attempts. Try again in 15 minute(s).' });
      if (!account || account.username !== body.username || account.password !== body.password) {
        failures[key] = (failures[key] || 0) + 1;
        return send(401, { error: 'Wrong username or password.' });
      }
      failures[key] = 0;
      session.user = body.username;
      return send(200, statusBody());
    }
    if (p === '/api/auth/logout') { sessions.delete(sid); return send(200, { ok: true }); }
    if (p === '/api/auth/password') {
      if (body.current !== account.password) return send(400, { error: 'The current password is not correct.' });
      account.password = body.next;
      return send(200, { ok: true });
    }

    if (p === '/api/categories' && req.method === 'GET') {
      return send(200, { categories: counts(), uncategorized: entries.filter((e) => !e.categoryId).length });
    }
    if (p === '/api/categories' && req.method === 'POST') {
      const name = (body.name || '').trim();
      if (!name) return send(400, { error: 'Enter a category name.' });
      if (categories.some((c) => c.name.toLowerCase() === name.toLowerCase())) {
        return send(400, { error: 'A category called "' + name + '" already exists.' });
      }
      const c = { id: nextId++, name };
      categories.push(c);
      return send(200, { id: c.id, name: c.name, entryCount: 0 });
    }
    if ((m = p.match(/^\/api\/categories\/(\d+)$/))) {
      const id = Number(m[1]);
      const c = categories.find((x) => x.id === id);
      if (!c) return send(404, { error: 'Category not found.' });
      if (req.method === 'PUT') { c.name = (body.name || '').trim() || c.name; return send(200, { ok: true }); }
      categories = categories.filter((x) => x.id !== id);
      entries.forEach((e) => { if (e.categoryId === id) e.categoryId = null; });
      return send(200, { ok: true });
    }

    if (p === '/api/entries' && req.method === 'GET') {
      const q = (url.searchParams.get('q') || '').toLowerCase();
      const cat = url.searchParams.get('category');
      const list = entries.filter((e) => {
        if (cat !== null && cat !== '') {
          if (Number(cat) === 0 ? e.categoryId : e.categoryId !== Number(cat)) return false;
        }
        return !q || [e.title, e.url, e.username, e.notes, catName(e.categoryId) || ''].join('\n').toLowerCase().includes(q);
      });
      return send(200, list.map(view));
    }
    if (p === '/api/entries' && req.method === 'POST') {
      if (!body.title || !body.title.trim()) {
        return send(400, { error: 'Please fix the highlighted fields.', fields: { title: 'Enter a title.' } });
      }
      entries.push({
        id: nextId++, categoryId: body.categoryId || null, title: body.title.trim(), url: body.url || '',
        username: body.username || '', password: body.password || '', notes: body.notes || '',
      });
      return send(200, { ok: true });
    }
    if ((m = p.match(/^\/api\/entries\/(\d+)$/))) {
      const id = Number(m[1]);
      const e = entries.find((x) => x.id === id);
      if (!e) return send(404, { error: 'Entry not found.' });
      if (req.method === 'GET') return send(200, view(e));
      if (req.method === 'PUT') {
        if (!body.title || !body.title.trim()) {
          return send(400, { error: 'Please fix the highlighted fields.', fields: { title: 'Enter a title.' } });
        }
        Object.assign(e, { categoryId: body.categoryId || null, title: body.title.trim(), url: body.url || '',
          username: body.username || '', password: body.password || '', notes: body.notes || '' });
        return send(200, view(e));
      }
      entries = entries.filter((x) => x.id !== id);
      return send(200, { ok: true });
    }

    if (p === '/api/export') {
      const fmt = url.searchParams.get('format') === 'txt' ? 'txt' : 'csv';
      const text = fmt === 'csv'
        ? 'Category,Title,URL,Username,Password,Notes\r\n' + entries.map(csvLine).join('\r\n') + '\r\n'
        : entries.map((e) => 'Title: ' + e.title + '\nPassword: ' + e.password + '\n').join('\n');
      res.writeHead(200, Object.assign({
        'Content-Type': (fmt === 'csv' ? 'text/csv' : 'text/plain') + ';charset=UTF-8',
        'Content-Disposition': 'attachment; filename="vault-test.' + fmt + '"',
      }, setCookie || {}));
      return res.end(text);
    }
    if (p === '/api/import' && req.method === 'POST') {
      // Only simple CSV (header row, no quoted commas) is understood by this stand-in.
      const lines = String(body.text || '').split(/\r?\n/).filter(Boolean);
      const head = (lines.shift() || '').split(',').map((h) => h.trim().toLowerCase());
      let imported = 0;
      let created = 0;
      lines.forEach((line) => {
        const cells = line.split(',');
        const rec = {};
        head.forEach((h, i) => { rec[h] = cells[i] || ''; });
        let cat = null;
        if (rec.category) {
          cat = categories.find((c) => c.name.toLowerCase() === rec.category.toLowerCase());
          if (!cat) { cat = { id: nextId++, name: rec.category }; categories.push(cat); created++; }
        }
        entries.push({ id: nextId++, categoryId: cat ? cat.id : null, title: rec.title || rec.url, url: rec.url || '',
          username: rec.username || '', password: rec.password || '', notes: rec.notes || '' });
        imported++;
      });
      return send(200, { imported, skippedDuplicates: 0, skippedInvalid: 0, categoriesCreated: created, problems: [] });
    }
    return send(404, { error: 'No such API address.' });
  });

  return new Promise((resolve) => {
    server.listen(0, '127.0.0.1', () => {
      const port = server.address().port;
      resolve({
        url: 'http://127.0.0.1:' + port,
        requests,
        close: () => new Promise((r) => server.close(r)),
      });
    });
  });
}

module.exports = { startFakeBackend };
