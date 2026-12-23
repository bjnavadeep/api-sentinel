# API Sentinel

**A real-time API availability and incident monitoring platform.**

API Sentinel periodically checks approved API endpoints, records HTTP status and response time, retries transient failures, detects incidents and recovery, and updates a private dashboard over WebSocket. It is designed as an intermediate Java full-stack portfolio project.

![API Sentinel dashboard (simulated training data)](docs/dashboard-preview.png)

## Features

- Account registration and session-based login; private workspaces
- Scheduled and on-demand API health checks, parallel processing and retries
- Live dashboard, uptime counters, response latency, incident timeline and check history
- Pause/resume endpoints; built-in simulated healthy, slow, retry and outage/recovery scenarios
- MySQL persistence and a self-contained H2 demo profile for local testing
- Server-side target allowlist, CSRF protection, BCrypt, account ownership checks, secure production cookie, basic rate limits and invitation-based registration
- GitHub Actions build/test pipeline, Dependabot, Docker deployment configuration

## Stack

Java 17 · Spring Boot 3.5 · Spring Security · Spring Data JPA · MySQL · Maven · HTML · CSS · JavaScript · WebSocket

## Run locally in VS Code

Prerequisites: Java 17+, MySQL 8+, VS Code with Java Extension Pack. The Maven wrapper will download Maven and dependencies on first use.

1. Clone this repository and open the cloned folder in VS Code.
2. Execute `database/setup.sql` as a MySQL administrator after replacing its password placeholder. The dedicated database account must not be the MySQL root account.
3. Copy `.env.example` to `.env`. On Windows PowerShell:

   ```powershell
   Copy-Item .env.example .env
   code .env
   ```

   Set `DB_PASSWORD` to the same actual local password you chose in SQL. Adjust `DB_URL` and `DB_USER` if required. Do not use quotes around values. The local `.env` is excluded from Git; the example is intentionally secret-free.

4. Run:

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

   macOS/Linux: `./mvnw spring-boot:run`.

5. Open <http://localhost:8080>, create your account, then sign in. The sample monitors demonstrate the workflow without external API dependencies.

### Local demo without MySQL

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"
```

This uses an in-memory H2 database; demo data is reset on restart. Do not use this profile on the public internet.

### Tests

```powershell
.\mvnw.cmd clean verify
```

Tests include failure/recovery, retry logic, ownership isolation, target validation, CSRF, registration invitations, and rate limiting.

## Architecture

```mermaid
flowchart LR
    Browser["HTML / CSS / JavaScript"] --> Security["Spring Security"]
    Security --> REST["REST controllers"]
    REST --> Service["Account & monitor services"]
    Scheduler["Scheduled engine"] --> Worker["Parallel check workers"]
    Worker --> Probe["Approved HTTPS endpoints"]
    Worker --> Recorder["Check / incident recorder"]
    Service --> JPA["Spring Data JPA"]
    Recorder --> JPA
    JPA --> MySQL[("MySQL")]
    Recorder --> WS["Authenticated WebSocket"]
    WS --> Browser
```

| Path | Responsibility |
|---|---|
| `src/main/java/com/apisentinel/config/` | Security, WebSocket, startup checks, request limits |
| `model/` | Account, Monitor, CheckResult, Incident entities |
| `repository/` | JPA database access and owner-based queries |
| `service/` | Authentication support, target policy, monitoring engine, retries, persistence |
| `web/` | REST controllers, request validation, error responses |
| `src/main/resources/static/` | Login page, dashboard HTML/CSS and JavaScript |
| `src/main/resources/application*.properties` | Local, demo and production profiles |
| `src/test/` | Automated Java and HTTP security tests |
| `database/` | MySQL database setup |
| `.github/` | CI and dependency update configuration |
| `Dockerfile`, `compose.yaml` | Container-based deployment |
| `.env.example`, `.gitignore` | Safe configuration template and secret exclusions |

Details: [project explanation](PROJECT_EXPLANATION.md), [trainer guide](TRAINER_GUIDE.md), [deployment](DEPLOYMENT.md), [security](SECURITY.md).

## Status and limitations

The public repository is not itself a live Java server. Deploy it with a private MySQL database and a trusted HTTPS reverse proxy (see deployment guide). Demo screenshots use simulated results, not uptime guarantees or live production data.

This is a training/portfolio application, not an audited enterprise service. It intentionally restricts monitoring to exact operator-approved targets instead of arbitrary URLs, uses a single application instance and in-memory request limits, and does not include email verification, password reset, MFA or distributed scheduling. Do not expose a production deployment before configuring secrets, network restrictions, backup and retention policies.

### Zero-cost demo deployment

See [Free deployment guide](FREE_DEPLOYMENT.md) and the explicit free web service Blueprint in `render.yaml`. A free MySQL service must be provisioned separately; neither provider is guaranteed to offer a no-cost plan on every account. Do not approve billable resources.
