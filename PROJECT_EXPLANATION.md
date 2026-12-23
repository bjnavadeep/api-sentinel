# API Sentinel v2 — Understand the entire project

## What we actually created

We created a full-stack **API health monitoring and automatic failure detection tool**, not a conventional management CRUD project. A user signs in, selects an approved endpoint, and the Java backend checks it periodically. It measures response latency, classifies health, retries transient problems, stores results, opens exactly one incident per continuous outage and closes it on recovery. The dashboard updates through WebSockets without requiring the user to manually reload. Users have separate monitoring workspaces.

An API (Application Programming Interface) allows two applications to communicate. If an e-commerce payment API or authentication API fails, dependent services can stop working. API Sentinel helps a developer see availability and failure conditions earlier.

## End-to-end data flow

```text
Browser (HTML + CSS + JS)
    | Registration / login + CSRF
    v
Spring Security -> AccountService -> AccountRepository -> MySQL
    |
    | Valid authenticated session
    v
MonitoringController (REST + JSON)
    |                         ^
    v                         | WebSocket refresh notification
MonitorService               LiveUpdates
    |                         ^
    v                         |
MonitorRepository       CheckRecorder (@Transactional)
    |                         ^
    v                         |
MySQL       Scheduler -> MonitoringEngine -> worker pool -> RetryPolicy -> ProbeClient
```

## Authentication: what happens technically

1. The user opens localhost:8080. Spring Security checks for a valid session. An anonymous user is redirected to login.html; protected REST calls return 401.
2. Registration sends a JSON body containing name, email and password to POST /api/auth/register along with a CSRF token.
3. AuthController validates it. AccountService normalizes the email, checks uniqueness and encodes the password using BCrypt (the password is never stored in plain text). AccountRepository persists the account.
4. The user enters email and password on the login form. Spring Security loads the account via UserDetailsService and compares the submitted password with the stored hash.
5. On success Spring Security creates an authenticated security context and rotates the HTTP session ID. The browser receives the JSESSIONID cookie, not the password or a JWT. An invalid credential receives 401.
6. Every later API request resolves the authenticated WorkspaceUser principal; the server uses its id, not an id provided by the browser. Monitor queries filter owner_id; check and incident queries filter the owned monitor IDs. Attempting to read or pause another user's monitor returns 404.
7. On logout, the session is invalidated, browser cookie cleared and associated sockets closed. The next protected request requires login again.
8. CSRF tokens protect POST/PATCH/logout requests so a different website cannot easily trick a signed-in browser into changing monitoring state.

## Monitoring: how a cycle works

1. MonitorService validates a target against the exact public HTTPS allowlist (or a simulated target) and stores a Monitor for the current account.
2. Spring Scheduler triggers MonitoringEngine every 30 seconds. Manual checks trigger the engine only for the current account.
3. AtomicBoolean allows only one cycle at a time; the coordinator submits each active monitor to an ExecutorService with five worker threads.
4. ProbeClient uses Java HttpClient for approved HTTPS endpoints, with a 4-second timeout and no redirects. Demo targets use deterministic simulated results.
5. RetryPolicy classifies the final outcome:
   - UP: 2xx response below 1,000 ms.
   - SLOW: 2xx response at/above 1,000 ms.
   - DOWN: final non-2xx or connection failure.
   - Transient failures (network error, HTTP 429, 5xx) can retry up to 3 total attempts. Permanent 4xx except 429 and redirects are not retried.
6. CheckRecorder saves the result, updates totals and opens/closes an incident within a transaction with a monitor row lock. Consecutive failures share one incident.
7. LiveUpdates sends a refresh event only to WebSocket connections authenticated as the monitor's owner. The frontend requests the latest JSON dashboard and redraws charts. If the socket disconnects, it polls every 10 seconds.

## Database tables

| Table | Important columns | Purpose |
|---|---|---|
| sentinel_accounts | id, name, email (unique), password_hash, created_at | Registered users |
| api_monitors | id, owner_id, name, target, active, status, total_checks, successful_checks, latency_ms | One monitored endpoint and summary |
| check_results | id, monitor_id, checked_at, status, http_code, latency_ms, attempts, message | Individual completed checks |
| incidents | id, monitor_id, started_at, resolved_at, reason, resolution | Outages and recoveries |

Logical relationships: Account → many Monitors; Monitor → many CheckResults and Incidents. This training project stores numeric reference ids; application code enforces ownership and Hibernate indexes the monitor owner and histories. owner_id can remain null only for unclaimed v1 rows; newly created monitors always have an owner. No user can access an unassigned row. The old tables are preserved.

Observed uptime = successful checks ÷ all completed checks × 100. Slow responses count as successes. Average latency uses successful final-attempt latency only. Incident duration is the difference between the observed failure and recovery. These are sampled estimates, not exact SLA guarantees. Demo numbers are synthetic.

## Folder-by-folder explanation

```text
api-sentinel/
├── pom.xml
├── mvnw, mvnw.cmd, .mvn/wrapper/
├── .vscode/
├── database/setup.sql
├── .env.example, .gitignore
├── Dockerfile, compose.yaml
├── .github/
├── docs/
├── README.md
├── PROJECT_EXPLANATION.md
├── TRAINER_GUIDE.md
├── DEPLOYMENT.md, SECURITY.md
└── src/
    ├── main/
    │   ├── java/com/apisentinel/
    │   │   ├── ApiSentinelApplication.java
    │   │   ├── config/
    │   │   ├── model/
    │   │   ├── repository/
    │   │   ├── service/
    │   │   └── web/
    │   └── resources/
    │       ├── application.properties
    │       ├── application-demo.properties
    │       └── static/
    └── test/java/com/apisentinel/
```

### 1. pom.xml — Project Object Model
Maven reads dependencies and build information. We use Spring Boot Web (REST/Tomcat), Security (authentication and authorization), Data JPA (database), WebSocket (live updates), Validation (input checks), MySQL driver, H2 for demo/test, and JUnit. Maven Wrapper lets you run Maven without manually installing it.

### 2. ApiSentinelApplication.java — Entry point
@SpringBootApplication starts Spring Boot and enables component scanning and auto-configuration. @EnableScheduling permits timer-triggered checks.

### 3. config/ — Configuration and live communication
- SecurityConfig.java: security filter chain, permitted/protected routes, login/logout behavior, BCrypt encoder, account authentication, CSRF and session handling.
- WorkspaceUser.java: implements UserDetails and carries the authenticated account's identity and ROLE_USER. Encoded credentials are erased from the principal after authentication.
- WebSocketConfig.java: registers /ws/updates and associates sockets with HTTP sessions.
- LiveUpdates.java: manages authenticated connections and owner-specific refresh events; closes sockets on logout/session destruction.

### 4. model/ — Java entities and enumeration
- Account.java: user table structure and email uniqueness.
- Monitor.java: monitored endpoint, owner, health and latest/cumulative metrics.
- CheckResult.java: a completed check.
- Incident.java: the beginning/end and reason for an outage.
- Status.java: enum values UP, SLOW, DOWN, PENDING.

### 5. repository/ — Database access layer
- AccountRepository: email lookup, account persistence, write lock.
- MonitorRepository: owner-filtered retrieval, ownership verification, startup import and locking.
- CheckRepository: recent check histories by owned monitors.
- IncidentRepository: finds open incidents and owned incident history.

Spring Data JPA implements JpaRepository and derived query methods. We do not write repetitive SQL for common CRUD operations. Repositories are injected into services.

### 6. service/ — Actual business logic
- AccountService: registration, email normalization, BCrypt encoding, initial demo monitors and explicit v1 data import.
- MonitorService: validate approved targets, add, pause/resume, account limit and ownership checks.
- MonitoringEngine: scheduling, fixed-size worker thread pool, non-overlapping cycles.
- ProbeClient: performs HTTP GET to safe approved endpoints or deterministic demo probe.
- RetryPolicy: retries transient failures and decides health state.
- CheckRecorder: updates database and handles transitions between outage and recovery.
- TargetPolicy: allowlist to prevent arbitrary server-side requests.

### 7. web/ — REST API (controller layer)
AuthController handles registration, current user and CSRF. MonitoringController accepts frontend requests, obtains the authenticated user, calls services, prepares dashboard data and returns JSON. ApiErrors provides API error responses without stack traces.

| Method | Route | Purpose |
|---|---|---|
| GET | /api/auth/csrf | Retrieve CSRF token |
| POST | /api/auth/register | Register account |
| POST | /login | Spring Security sign-in |
| GET | /api/auth/me | Current account profile |
| POST | /logout | Sign out |
| GET | /api/dashboard | Own health/summary/history |
| GET | /api/targets | List approved live/demo endpoints |
| POST | /api/monitors | Add an owned monitor |
| PATCH | /api/monitors/{id}/active | Pause/resume owned monitor |
| GET | /api/monitors/{id}/history | History of owned monitor |
| POST | /api/checks/run | Trigger own check batch |
| WS | /ws/updates | Secure owner-specific refresh events |

### 8. resources/ — Configuration and frontend
- application.properties: MySQL URL, env credentials, port, scheduler timing, thresholds and session settings.
- application-demo.properties: override database with temporary H2.
- static/login.html: registration and login screen.
- static/auth.css: authentication layout.
- static/auth.js: form validation/submit, CSRF and sign-in handling.
- static/index.html: monitoring dashboard.
- static/styles.css: responsive UI and account controls.
- static/app.js: fetch REST data, sends CSRF headers, displays profile and status/latency charts, controls WebSocket, handles logout.

Spring Boot serves frontend and backend at the same origin. No React, external frontend framework or separate development server is needed.

### 9. src/test/ — Automated verification
Tests check request/response classification, retry behavior, allowlisting, outage/recovery transitions, pause/resume, non-overlap, anonymous access, CSRF, ownership rejection and explicit legacy import.

### 10. .vscode/, database/, docs/, deployment files
Maven generates the runnable JAR in target/ after a successful build. .vscode contains launch and extension recommendations. database/setup.sql creates the database/user. docs contains demonstration screenshots. Maven's target directory is generated during a normal build.

## 60-second explanation for trainer

My project, API Sentinel, is a real-time API failure detection and performance monitoring system. It uses Java and Spring Boot for the backend, HTML/CSS/JavaScript for the dashboard, and MySQL for persistent data. Users register and authenticate via Spring Security with BCrypt-hashed passwords, CSRF protection and HTTP sessions. Their monitors are isolated using the authenticated owner's ID.

Spring Scheduler triggers a concurrent monitoring engine every 30 seconds. Java HttpClient checks approved endpoints via a fixed thread pool. RetryPolicy handles transient failures before categorizing endpoints as UP, SLOW or DOWN. A transactional JPA service stores measurements and detects outage and recovery transitions. WebSockets notify the correct user's dashboard to refresh automatically. This demonstrates authentication, concurrency, scheduling, networking, data persistence and frontend-backend integration beyond simple CRUD.

## What to highlight in an interview
OOP (encapsulation and interfaces), dependency injection, controller/service/repository layers, REST, JSON, Java collections, ExecutorService, CompletableFuture, AtomicBoolean, HTTP client, exception handling, JPA/Hibernate, database transactions, BCrypt hashing, authorization versus authentication, CSRF, HTTP sessions, WebSocket versus normal HTTP, and endpoint safety.
