# Deployment

GitHub hosts the source code. GitHub Pages cannot run a JVM or a database. Use a Java/container hosting provider with MySQL, e.g. Railway, or your own server with Docker. Review the hosting plan and spending caps before provisioning resources.

## Managed host (Railway or compatible Docker hosting)

1. Create a project, add a private MySQL service with a persistent volume, and create a dedicated database/schema and non-root application user with schema-level privileges (use the provider's documented database tools).
2. Connect the GitHub repository to a web service that builds its root Dockerfile. Deploy one application instance.
3. Set these runtime variables in the hosting secret manager, not in Git:
   - `SPRING_PROFILES_ACTIVE=production`
   - `DB_URL=jdbc:mysql://PRIVATE_DATABASE_HOST:3306/api_sentinel?serverTimezone=UTC` (use the provider's documented TLS options; verify certificate and hostname if database is reached via an untrusted network)
   - `DB_USER`: dedicated application account, never root
   - `DB_PASSWORD`: a unique strong secret
   - `SENTINEL_REGISTRATION_ENABLED=true` and `SENTINEL_REGISTRATION_CODE`: a unique random invitation secret, minimum 24 characters (generate locally with a trusted password manager); or set registration to false if accounts are already provisioned
   - `SENTINEL_APPROVED_URLS`: comma-separated, exact trusted public HTTPS endpoints. Disable real probes by using an empty list when demo-only monitoring is sufficient.
   - `PORT`: use the host-provided port or 8080.
4. Keep the database private; do not enable a public TCP proxy. Limit outbound access to approved public endpoints and the database; block metadata, loopback and private network targets except the database connection itself. Restrict SSRF risks with egress policy, not only Java URL parsing.
5. Configure the platform's HTTPS domain, trusted forwarding headers and WebSocket support. The application must only be reachable through the trusted proxy, which strips client-supplied forwarded headers. Apply edge request body limits (e.g. 16 KiB for API requests), connection controls, and rate limits. Use a high-entropy registration code and share it privately with your trainer.
6. Check the public HTTPS login page. Register a test account with the invitation, sign in, verify dashboard and WebSocket updates, and confirm data persists after restart. Confirm the session cookie is Secure, HttpOnly and SameSite=Lax; a request without a session must not access dashboard APIs; test separate accounts.
7. Enable secret scanning if supported by the GitHub account and repository settings. Enable dependency alerts, inspect CI, and monitor advisories. Set backups, database-size/retention controls and usage alerts. Rotate secrets immediately if exposed.

## Docker Compose on your own host

With Docker Engine and the Compose plugin, copy `.env.example` to `.env`, set independent strong DB/root passwords and an invitation code, then run:

```sh
docker compose up --build -d
```

Compose keeps the database on an internal network and publishes the web port on loopback only. Put a trusted TLS reverse proxy on the host in front of localhost:8080. Do not expose port 8080 or 3306 to the public network. Secure cookies require HTTPS; direct HTTP access is not the public deployment. A new MySQL named volume is created, and data persists across normal app restarts. Changing a password environment variable alone does not rotate credentials in an existing MySQL volume; rotate within MySQL as well.

The platform must enforce edge limits and network isolation. Production config refuses missing/non-root MySQL credentials, insecure session cookies, legacy-owner migration and open registration without a sufficiently long invitation. It does not replace cloud/firewall configuration, TLS, secret management, or operational monitoring.

## Operational notes

- Keep one application instance: scheduler and session state are in process.
- Check results accumulate; schedule a retention policy and backups appropriate to the demonstration duration. The app is not intended for unbounded public workloads.
- The default scheduler runs every 30 seconds and checks approved endpoints. Obtain permission for targets and use demo endpoints when uncertain.
- A public source repository is safe only if no secrets, database dumps, private account records or real configuration are committed.
