# Zero-cost portfolio deployment (candidate)

Use a public GitHub repository (source only), a Render **Free** Docker web service, and an Aiven **Free** MySQL database, if both free plans are offered for your account and region. Provider plans may change. We have not verified the currently selectable account plans or provisioned either service. Do not add subscriptions, paid trials, paid disks, automatic upgrades, or payment methods. Review the total charges and what happens when free quotas are exhausted before confirming: only proceed when both have no billable resources and no automatic overage charges.

## 1. Publish the repository

Push the source tree to GitHub. Never commit a real `.env`, private keys, MySQL backups, provider credentials or the invitation secret.

## 2. MySQL: Aiven

- Sign in or create an account at [Aiven Console](https://console.aiven.io/).
- Choose MySQL only if an ongoing **Free** plan is available (not a paid plan or a time-limited trial), select a region, and verify the total is zero.
- Create a schema named `api_sentinel` (or use the provider-approved schema name), and a dedicated application user with only that schema's privileges for SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES and DROP. Do not use the database administrator account in the web app.
- Obtain the host, port and public provider CA certificate from your provider console. Keep database passwords in the host secret manager. Restrict incoming DB traffic to the web host's documented outbound IP ranges if supported; never make the database unauthenticated. A hosted database on a separate provider may require public TCP access, so TLS identity verification is mandatory.
- Never copy the database-admin password, private keys or real records into GitHub.

## 3. Render: free Java web service

- Sign in at [Render Dashboard](https://dashboard.render.com/).
- Connect only the API Sentinel repository to Render. Review GitHub authorization scope.
- Create from this repository's Blueprint (`render.yaml`); verify that the only resource to be created is a **Free** web service. Alternatively choose New Web Service, Docker runtime, Free instance, repository root. Do not add a paid disk or database.
- The Blueprint requests one free Docker service and a modest JVM memory configuration; this is untested on the provider's actual resource limit.
- Set required private environment variables: `DB_USER`, `DB_PASSWORD`, `DB_URL`, and a generated random `SENTINEL_REGISTRATION_CODE` (at least 24 characters). Use distinct database and invitation secrets.
- Add the public provider CA certificate as a secret file named `mysql-ca.pem` (Render mounts it under `/etc/secrets/`). The startup script builds a certificate-only truststore as the non-root application user.
- Example JDBC URL, replacing HOST, PORT and DATABASE with your actual provider details:

  ```text
  jdbc:mysql://HOST:PORT/DATABASE?serverTimezone=UTC&sslMode=VERIFY_IDENTITY&trustCertificateKeyStoreUrl=file:/tmp/sentinel-mysql-trust.p12&trustCertificateKeyStoreType=PKCS12&trustCertificateKeyStorePassword=changeit
  ```

  The word `changeit` here is the password of a temporary truststore containing **only public CA certificates**; it is not the database password. Never use this as a DB credential. If the certificate/key format or provider hostname differs, follow the provider's verified TLS instructions. Never switch off certificate or hostname verification.
- Set `SENTINEL_APPROVED_URLS` to empty to use only the simulated scenarios, or an exact explicit allowlist of authorized public endpoints (with operator approval).
- Use the free HTTPS provider URL. Do not open inbound MySQL or Java debug ports.
- Verify the health endpoint, register with the private invite, sign in, add a simulated monitor, confirm WebSocket updates and confirm account data persists after a restart. Verify the production session cookie and unauthenticated API rejection.

## Free-tier trade-offs

- A free web service may sleep when idle or stop when free quotas are exhausted. Cold starts can take time. The scheduler cannot run while the service is asleep. It is not an always-on monitoring solution.
- MySQL storage/connectivity, backups and retention are limited; stop the demo before quotas are exceeded. Never use this free deployment for uncontrolled workloads.
- There is no promise that these providers will keep the same free plans indefinitely or offer the plans in every region. If either asks for a paid plan or automatic overage billing, stop rather than incur costs.
- The repository can remain public even if live hosting is unavailable.

See [DEPLOYMENT.md](DEPLOYMENT.md) for secure deployment requirements and [SECURITY.md](SECURITY.md) for limitations.
