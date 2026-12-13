# TravelMate API (Spring Boot)

Java 17+, Spring Boot 3.3, Spring Data JPA, Spring Security + JWT, Flyway, PostgreSQL.

```powershell
.\mvnw.cmd spring-boot:run     # run on http://localhost:8080 (reads ..\.env)
.\mvnw.cmd test                # 90 tests on in-memory H2 (PostgreSQL mode)
.\mvnw.cmd -DskipTests package # target\travelmate-backend.jar
```

* Configuration: `src/main/resources/application.yml` (all values overridable by environment variables; see the root
  `.env.example`).
* Migrations: `src/main/resources/db/migration` (V1 schema, V2 India catalogue, V3 reference data + demo users).
* API docs at runtime: `/swagger-ui.html`; static reference: `../docs/API.md`.
* `Dockerfile` is used by Render's Docker runtime (`render.yaml`); it is not needed for local development.
