# Security policy

This is an educational portfolio project, not a security-certified product.

## Implemented controls

- BCrypt (cost 12) password hashes, no plaintext credential persistence.
- Spring Security session authentication; session-ID rotation at sign-in; logout invalidation; private REST and WebSocket endpoints; CSRF protection on writes.
- Owner-scoped repository queries and a per-workspace monitor cap.
- Exact operator-managed HTTPS target allowlist, no redirects, request timeouts, no response body storage.
- Basic fixed-window request rate limits (single-instance only) and production invite gate.
- Secure production cookies, baseline Content Security Policy, referrer policy, standard Spring Security headers.
- Local `.env` excluded from Git, example without real secrets, dedicated DB user, isolated container database.
- CI tests and dependency update configuration.

## Before public deployment

Follow [DEPLOYMENT.md](DEPLOYMENT.md). Use HTTPS, private MySQL, edge rate/size limits, safe DNS/egress restrictions, persistent data backups/retention, dependency monitoring and secret rotation. Invitation codes are not a replacement for account verification or MFA. Explicitly allow only endpoint operators you trust. Never place credentials in monitored URLs. Operator-managed DNS and network policy are necessary to mitigate DNS rebinding and unexpected private destinations.

## Reporting

Please report suspected vulnerabilities privately to the repository owner, rather than posting credentials, exploit details or personal data in a public issue. Include reproducible steps and the affected version without real private data. No bounty or response SLA is implied.
