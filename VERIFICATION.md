# Verification summary

Local validation of the v3 source:

- Main Java sources compiled for Java 17 using the previous working application's Spring Boot 3.5.8 runtime libraries.
- Spring Boot started successfully with H2 demo storage.
- 17 HTTP smoke assertions passed: anonymous API access rejected, public registration settings omit invitation secret, missing CSRF rejected, missing invitation rejected, invited account creation, login, authenticated dashboard, forbidden internal URL, allowed demo endpoint creation, second account creation/login, cross-account history/update denied, check execution, logout, logged-out access denied, and login rate-limit enforcement.
- Session ID rotation and presence of a Content-Security-Policy header were also checked.
- Git ignore checks verified .env, .env.production and key files are excluded; .env.example is included. A basic scan found no matching private-key or common access-token patterns in staged tracked text.
- JUnit tests are included. The Maven wrapper was unable to download Maven in this workspace because Java DNS/network access was unavailable, so the full Maven CI run must still be verified on GitHub or locally.
- Smoke tests used H2, not deployed MySQL. Docker, proxy TLS behavior and live MySQL must be verified on the chosen hosting platform before public use.

These checks do not constitute a penetration test or a guarantee against all vulnerabilities.
