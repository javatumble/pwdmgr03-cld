'use strict';
const path = require('path');
const express = require('express');
const { createApiProxy, sameOriginGuard, securityHeaders } = require('./lib/proxy');

const PUBLIC_DIR = path.join(__dirname, 'public');

function createApp({ backendUrl = 'http://localhost:8081' } = {}) {
  const app = express();
  app.disable('x-powered-by');

  app.use(securityHeaders);

  // Everything under /api goes to the Spring backend. We do NOT parse the body here (no express.json):
  // the proxy streams it through untouched.
  app.use('/api', sameOriginGuard, createApiProxy(backendUrl));

  // The two pages. Whether you may see index.html is decided by the backend: the page asks
  // /api/auth/status and sends you to /login when you are not signed in.
  app.get('/login', (req, res) => res.sendFile(path.join(PUBLIC_DIR, 'login.html')));
  app.get(['/', '/index.html'], (req, res) => res.sendFile(path.join(PUBLIC_DIR, 'index.html')));

  // style.css and the files in js/
  app.use(express.static(PUBLIC_DIR, { index: false }));

  return app;
}

module.exports = { createApp };

// Start the server only when this file is run directly (node server.js), not when a test requires it.
if (require.main === module) {
  const port = Number(process.env.PORT) || 3000;
  const backendUrl = process.env.BACKEND_URL || 'http://localhost:8081';
  createApp({ backendUrl }).listen(port, '127.0.0.1', () => {
    console.log(`Vault web on http://localhost:${port}  (API forwarded to ${backendUrl})`);
  });
}
