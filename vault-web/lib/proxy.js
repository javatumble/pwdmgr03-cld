'use strict';
// Plain Node middleware (no Express needed), so it is easy to test.
// Each function has the shape (req, res, next) that Express understands.

const http = require('http');
const https = require('https');

// Headers that describe ONE network hop and must not be copied to the next hop.
const HOP_BY_HOP = ['connection', 'keep-alive', 'proxy-connection', 'transfer-encoding', 'upgrade', 'te', 'trailer'];

function sendJson(res, status, body) {
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8' });
  res.end(JSON.stringify(body));
}

/**
 * Forwards every request to the Spring backend and sends the answer back unchanged
 * (status, headers, body, and the login cookie in Set-Cookie).
 */
function createApiProxy(backendUrl, options = {}) {
  const target = new URL(backendUrl);
  const transport = target.protocol === 'https:' ? https : http;
  const timeoutMs = options.timeoutMs || 15000;

  return function apiProxy(req, res) {
    const headers = { ...req.headers };
    HOP_BY_HOP.forEach((h) => delete headers[h]);
    delete headers.host; // the backend has its own host name

    const upstream = transport.request(
      {
        protocol: target.protocol,
        hostname: target.hostname,
        port: target.port || (target.protocol === 'https:' ? 443 : 80),
        method: req.method,
        // Inside app.use('/api', ...) Express shortens req.url, but originalUrl is complete.
        path: req.originalUrl || req.url,
        headers,
        timeout: timeoutMs,
      },
      (answer) => {
        const out = { ...answer.headers };
        HOP_BY_HOP.forEach((h) => delete out[h]);
        res.writeHead(answer.statusCode, out);
        answer.pipe(res);
      }
    );

    upstream.on('timeout', () => upstream.destroy(new Error('The backend took too long to answer.')));
    upstream.on('error', () => {
      if (!res.headersSent) {
        sendJson(res, 502, { error: 'The backend is not reachable. Is vault-api running?' });
      } else {
        res.destroy();
      }
    });

    req.pipe(upstream); // stream the request body (JSON) to the backend
  };
}

/**
 * Refuses a changing request (POST, PUT, DELETE) whose Origin header names another website.
 * Browsers always send Origin on such requests, so a forged form on evil.example is stopped here
 * even before the backend's CSRF token check.
 */
function sameOriginGuard(req, res, next) {
  const safe = req.method === 'GET' || req.method === 'HEAD' || req.method === 'OPTIONS';
  const origin = req.headers.origin;
  if (!safe && origin) {
    let host = '';
    try { host = new URL(origin).host; } catch (e) { host = ''; }
    if (host !== req.headers.host) {
      return sendJson(res, 403, { error: 'Cross-site requests are not allowed.' });
    }
  }
  return next();
}

/** Browser hardening headers for every response. */
function securityHeaders(req, res, next) {
  res.setHeader('Content-Security-Policy',
    "default-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'; " +
    "form-action 'self'; frame-ancestors 'none'; base-uri 'none'");
  res.setHeader('X-Content-Type-Options', 'nosniff');
  res.setHeader('X-Frame-Options', 'DENY');
  res.setHeader('Referrer-Policy', 'no-referrer');
  if (!/^\/(style\.css|js\/)/.test(req.url)) res.setHeader('Cache-Control', 'no-store');
  next();
}

module.exports = { createApiProxy, sameOriginGuard, securityHeaders };
