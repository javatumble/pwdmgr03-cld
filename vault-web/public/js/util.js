// Small pure helpers. They work in the browser (global VaultUtil) and in Node (require) so Jest can test them.
(function (root, factory) {
  if (typeof module === 'object' && module.exports) module.exports = factory();
  else root.VaultUtil = factory();
}(typeof self !== 'undefined' ? self : this, function () {
  'use strict';

  /** Returns a safe absolute http(s) address for a link, or null (so "javascript:..." never becomes a link). */
  function safeUrl(u) {
    if (!u) return null;
    const withProto = /^[a-z][a-z0-9+.-]*:\/\//i.test(u) ? u : 'https://' + u;
    try {
      const parsed = new URL(withProto);
      return ['http:', 'https:'].indexOf(parsed.protocol) >= 0 ? parsed.href : null;
    } catch (e) {
      return null;
    }
  }

  /** A random password. randomValues defaults to the browser's crypto, and can be replaced in tests. */
  function generatePassword(length, randomValues) {
    const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%^&*-_=+';
    const n = length || 16;
    const bytes = new Uint32Array(n);
    (randomValues || function (a) { return crypto.getRandomValues(a); })(bytes);
    let out = '';
    for (let i = 0; i < n; i++) out += chars.charAt(bytes[i] % chars.length);
    return out;
  }

  /** {q:'bank', category:3, empty:''} gives "q=bank&category=3" (empty values are left out). */
  function buildQuery(params) {
    const parts = [];
    Object.keys(params || {}).forEach(function (k) {
      const v = params[k];
      if (v === undefined || v === null || v === '') return;
      parts.push(encodeURIComponent(k) + '=' + encodeURIComponent(String(v)));
    });
    return parts.join('&');
  }

  function plural(n, one, many) {
    return n + ' ' + (n === 1 ? one : many);
  }

  /** One sentence describing an import result from the backend. */
  function importSummary(r) {
    let text = 'Imported ' + plural(r.imported, 'entry', 'entries');
    const skipped = (r.skippedDuplicates || 0) + (r.skippedInvalid || 0);
    if (skipped) text += ', skipped ' + skipped;
    if (r.categoriesCreated) text += ', created ' + plural(r.categoriesCreated, 'category', 'categories');
    return text;
  }

  return { safeUrl, generatePassword, buildQuery, plural, importSummary };
}));
