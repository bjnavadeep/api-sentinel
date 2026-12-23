# API Sentinel v2 — submission and viva guide

## Authentication enhancement

Version 3 includes account registration, Spring Security login/logout, BCrypt password storage, CSRF protection, account-scoped data, invitation-based production registration and deployment configuration. Register and sign in before using the dashboard.

## Project abstract

Web applications depend on reliable APIs, but manually checking availability and response time is inefficient. API Sentinel is a Java full-stack monitoring application that periodically checks approved endpoints, executes probes concurrently, classifies responses by HTTP status and latency, retries transient failures and records outages and observed recoveries. The Spring Boot backend uses Java HttpClient, an ExecutorService, a scheduled trigger and Spring Data JPA with MySQL. A responsive HTML, CSS and JavaScript dashboard consumes REST APIs and receives WebSocket notifications for updated health, response-time history and incidents. Deterministic demo endpoints make failure, retry and recovery behavior easy to demonstrate without relying on a remote service.

## Problem statement

Develop a central monitoring system to detect API unavailability, identify slow responses and track incident duration automatically instead of repeatedly checking endpoints manually.

## Objectives

- Execute independent endpoint checks in parallel.
- Detect HTTP/network failures and distinguish slow success from downtime.
- Retry transient failures before marking an endpoint down.
- Record a single incident for each continuous observed outage.
- Store check history and derive availability and latency statistics.
- Update a browser dashboard without manual refresh.
- Support reliable classroom demonstrations with clearly labeled simulated targets.

## Project explanation (60–90 seconds)

“My project is API Sentinel, an API monitoring and failure detection system. When a user adds an approved endpoint, Spring Boot stores it using JPA. A scheduled task triggers monitoring every 30 seconds. A fixed pool of five worker threads makes HTTP checks concurrently, instead of checking all endpoints one by one. Each probe uses a timeout and retry policy. A successful but slow response is classified as SLOW, while a final non-2xx or connection failure is classified as DOWN. The final outcome is saved in MySQL, and the transaction opens or resolves incidents based on previous failures. The dashboard uses REST for JSON data and WebSocket events to retrieve fresh results automatically. AtomicBoolean prevents overlapping cycles within one JVM, and a transaction with a monitor row lock protects incident updates. I included simulated endpoints to demonstrate retries and outages reproducibly, plus approved live endpoints for real HTTP checks.”

## Viva questions and short answers

1. **Why did you choose this project?**  
   It demonstrates practical backend engineering: scheduling, multithreading, retries, network failures and state transitions, beyond database CRUD.

2. **What is REST API?**  
   A resource-oriented HTTP interface. The frontend uses GET to retrieve dashboard data, POST to add monitors or start checks, and PATCH to change the active state.

3. **Why Spring Boot?**  
   It provides automatic configuration, dependency injection, embedded Tomcat and integration with REST, JPA, scheduling and WebSockets.

4. **What is dependency injection?**  
   Spring creates required objects and passes them through constructors; for example MonitoringEngine receives RetryPolicy and CheckRecorder.

5. **What is ExecutorService?**  
   Java's thread-pool abstraction for submitting tasks to a limited number of workers. Here the fixed pool uses five worker threads.

6. **Why multithreading?**  
   HTTP requests spend time waiting on network I/O. Parallel checks reduce the time needed to check independent endpoints compared with sequential execution.

7. **How do you avoid two cycles running simultaneously?**  
   AtomicBoolean.compareAndSet(false,true) allows only one trigger to begin. The flag resets in a finally block when all futures finish.

8. **What is CompletableFuture?**  
   It represents an asynchronous computation. allOf waits for every submitted endpoint task to finish before ending the cycle.

9. **What if an API fails?**  
   Transient network failures, 429 and 5xx responses are retried up to three total attempts. After the final failure, the endpoint is DOWN and an incident is opened if none is already open.

10. **What is exponential backoff? Do you implement it?**  
    Exponential backoff increases wait times geometrically. This project uses simple increasing fixed waits of 150 and 300 ms; it does not claim a generalized exponential algorithm.

11. **How are 2xx, 4xx and 5xx handled?**  
    2xx is successful; permanent 4xx is treated as a failed check without retry, except 429. 5xx is considered potentially transient and is retried. Redirects are not followed or considered successes.

12. **What is latency?**  
    Elapsed time for a request through response headers, measured using System.nanoTime(). The displayed value is the final attempt, not total retry duration.

13. **How is uptime calculated?**  
    Successful checks divided by all completed checks, multiplied by 100. It is an observed sample-based estimate, not exact time-based uptime.

14. **REST vs WebSocket?**  
    REST is client-initiated request/response. WebSocket is a persistent, bidirectional connection. The server sends refresh events; the browser retrieves fresh REST data.

15. **What is JPA and Hibernate?**  
    JPA defines object-relational persistence APIs. Hibernate implements them and maps Java entities to MySQL tables.

16. **What is @Transactional?**  
    Operations inside the method commit or roll back atomically. A check outcome, monitor counters and incident transition are written together.

17. **Why a database row lock?**  
    Pessimistic write locking locks the monitor row while recording or pausing it, so those updates are serialized. Other monitor rows can still be written independently.

18. **Why no arbitrary API URL?**  
    Letting users make the server request unrestricted URLs can enable server-side request forgery. The local project uses a trusted exact HTTPS allowlist and refuses redirects.

19. **What are demo targets?**  
    Deterministic simulated results, not network observations. The outage demo cycles healthy → 503 → 503 → healthy, and the retry demo fails its first attempt but succeeds on the next.

20. **What are the limitations and future scope?**  
    It is a local single-instance project. Future improvements include email/webhook alerts, cloud deployment with egress controls, data retention, and distributed scheduling.

## Additional authentication viva

21. **Authentication vs authorization?** Authentication verifies identity; authorization decides whether that account can access a resource. We enforce ownership in database queries.
22. **Why BCrypt?** It is a salted, intentionally expensive one-way password hash. We store only its output.
23. **Why session authentication instead of JWT?** A same-origin browser app can use Spring's server-side sessions. A JSESSIONID cookie identifies the session and logout invalidates it.
24. **What is CSRF?** Cross-site request forgery can trick browsers into sending authenticated requests. Spring Security requires a valid CSRF token for state-changing routes.
25. **How do you isolate users?** A server-verified principal supplies owner_id. Repository queries filter monitor ownership and related check/incident records; cross-user monitor IDs return 404.
26. **What happens when a user logs out?** Spring Security invalidates the session, clears JSESSIONID, and closes WebSockets tied to the destroyed session.
27. **Is this production-ready?** It is a local teaching project. Public deployment requires HTTPS, rate limits, account verification/reset, and stronger network/operational controls.
