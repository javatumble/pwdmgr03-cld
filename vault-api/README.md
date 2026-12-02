# vault-api: Spring MVC 5 REST backend

JSON API for the vault. Java 1.8, Spring 5.3, JdbcTemplate, H2 (default) or MySQL 8, JUnit 5, Maven 3.

```bash
mvn test            # run the tests
mvn jetty:run       # API on http://localhost:8081
```

Data is stored in `./data` (H2). For MySQL: `mysql -u root -p < docs/mysql-setup.sql`, copy
`vault.properties.example` to `vault.properties`, edit it, and start again.

Deploy: `mvn clean package` builds `target/vault-api.war` for Tomcat 9 (not 10: Spring 5 uses `javax.*`).

API list: see the guide, or the controllers in `src/main/java/com/example/vault/web`.
Everything except `/api/auth/status`, `/api/auth/setup` and `/api/auth/login` needs a login session, and every
POST/PUT/DELETE needs the `X-CSRF-Token` header (the token comes from `GET /api/auth/status`).

Quick check with curl (the cookie jar keeps the session):

```bash
curl -s -c jar -b jar http://localhost:8081/api/auth/status
# copy the csrfToken from the answer, then:
curl -s -c jar -b jar -H "X-CSRF-Token: TOKEN" -H "Content-Type: application/json" \
     -d '{"username":"admin","password":"longenough1"}' http://localhost:8081/api/auth/setup
curl -s -b jar http://localhost:8081/api/entries
```
