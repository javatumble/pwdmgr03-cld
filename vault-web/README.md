# vault-web: Express frontend

Static pages (HTML, CSS, browser JavaScript) plus a small Express server. The server serves the pages and forwards
everything under `/api` to the Spring backend, so the browser only ever talks to one address.

```bash
npm install
npm test                 # Jest
npm start                # http://localhost:3000  (backend expected at http://localhost:8081)
```

Settings (environment variables): `PORT` (default 3000), `BACKEND_URL` (default `http://localhost:8081`).

```
server.js              Express app: static files, /api proxy
lib/proxy.js           proxy, same-origin guard, security headers (plain Node, no Express needed)
public/index.html      the vault screen         public/login.html   sign in / first-time setup
public/js/api.js       the only file that knows the API addresses (and the CSRF header)
public/js/util.js      small pure helpers       public/js/app.js    screen logic
tests/unit             Jest unit tests          tests/integration   proxy tests against a fake backend
tests/helpers/fake-backend.js   in-memory stand-in for the Java API
```
