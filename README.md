# Vault: Node/Express frontend + Spring 5 REST backend

Two programs. Start the backend first, then the frontend, then open http://localhost:3000.

```bash
# terminal 1: backend (JDK 8+, Maven 3)
cd vault-api && mvn jetty:run          # http://localhost:8081

# terminal 2: frontend (Node 18+)
cd vault-web && npm install && npm start   # http://localhost:3000
```

Tests: `cd vault-api && mvn test` and `cd vault-web && npm test`.
