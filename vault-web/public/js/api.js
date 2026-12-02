// The only file that knows the backend's addresses. It works in the browser (global VaultApi) and in Node.
(function (root, factory) {
  if (typeof module === 'object' && module.exports) module.exports = factory(require('./util.js'));
  else root.VaultApi = factory(root.VaultUtil);
}(typeof self !== 'undefined' ? self : this, function (util) {
  'use strict';

  /** An error answer from the backend: message for people, status code, and per-field messages. */
  class ApiError extends Error {
    constructor(message, status, fields) {
      super(message);
      this.name = 'ApiError';
      this.status = status;
      this.fields = fields || null;
    }
  }

  /**
   * options.fetch          the fetch function (replaced by a fake in tests)
   * options.onUnauthorized called when the backend says 401 (the page then goes to the login screen)
   */
  function createClient(options) {
    const opts = options || {};
    const doFetch = opts.fetch || function () { return fetch.apply(null, arguments); };
    let csrfToken = null;

    async function readJson(res) {
      try { return await res.json(); } catch (e) { return {}; }
    }

    async function request(method, path, body, extra) {
      const headers = { Accept: 'application/json' };
      if (body !== undefined) headers['Content-Type'] = 'application/json';
      if (method !== 'GET') {
        if (!csrfToken) await status();                 // learn the token before the first changing call
        headers['X-CSRF-Token'] = csrfToken;
      }
      const res = await doFetch(path, {
        method,
        headers,
        credentials: 'same-origin',
        body: body === undefined ? undefined : JSON.stringify(body),
      });
      const data = await readJson(res);
      if (data && data.csrfToken) csrfToken = data.csrfToken;
      if (res.ok) return data;
      if (res.status === 403) csrfToken = null;          // fetch a fresh token on the next try
      if (res.status === 401 && opts.onUnauthorized && !(extra && extra.quiet401)) opts.onUnauthorized();
      throw new ApiError(data.error || 'Request failed (' + res.status + ').', res.status, data.fields);
    }

    async function status() {
      const data = await request('GET', '/api/auth/status');
      csrfToken = data.csrfToken || csrfToken;
      return data;
    }

    return {
      status,
      setup: (username, password) => request('POST', '/api/auth/setup', { username, password }, { quiet401: true }),
      login: (username, password) => request('POST', '/api/auth/login', { username, password }, { quiet401: true }),
      logout: async () => { const r = await request('POST', '/api/auth/logout', {}); csrfToken = null; return r; },
      changePassword: (current, next) => request('POST', '/api/auth/password', { current, next }),

      categories: () => request('GET', '/api/categories'),
      addCategory: (name) => request('POST', '/api/categories', { name }),
      renameCategory: (id, name) => request('PUT', '/api/categories/' + id, { name }),
      deleteCategory: (id) => request('DELETE', '/api/categories/' + id),

      // scope: undefined or 'all' = every entry, 'none' = no category, a number = that category
      entries: (query) => {
        const q = query || {};
        return request('GET', '/api/entries?' + util.buildQuery({ q: q.q, category: scopeToParam(q.category) }));
      },
      createEntry: (entry) => request('POST', '/api/entries', entry),
      updateEntry: (id, entry) => request('PUT', '/api/entries/' + id, entry),
      deleteEntry: (id) => request('DELETE', '/api/entries/' + id),

      importText: (text, format, skipDuplicates) =>
        request('POST', '/api/import', { text, format: format || 'auto', skipDuplicates: skipDuplicates !== false }),
      // A plain link: the browser downloads it, the session cookie goes along automatically.
      exportUrl: (format, scope) =>
        '/api/export?' + util.buildQuery({ format: format || 'csv', category: scopeToParam(scope) }),
    };
  }

  function scopeToParam(scope) {
    if (scope === undefined || scope === null || scope === 'all') return undefined;
    if (scope === 'none') return 0;
    return scope;
  }

  return { createClient, ApiError };
}));
