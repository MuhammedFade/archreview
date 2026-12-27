# ArchReview

**Architecture and security reviews for new tools and vendors, without the spreadsheet.**

Before a team adopts a new SaaS product, vendor or internal system, someone has to check how it
handles sign-in, data, APIs, networking and recovery. In most small and mid-size companies that
review lives in email threads and spreadsheets, so nobody can see what's waiting, why something
was rejected, or which gaps keep coming up.

ArchReview gives that process a home. Teams submit a request, reviewers work through a weighted
checklist, the app scores the risk as they go, and every decision is recorded with who made it and why.

**Try it:** the live demo has one-click sign-in buttons for each role, so there's nothing to sign up for.
It runs on free hosting, so the first visit after a quiet spell takes about a minute to wake up.

![Dashboard](docs/screenshots/02-dashboard.png)

## Features

- **A real architecture review intake:** the business problem, the requirements and how the chosen
  solution meets them, assumptions, application type, where it's hosted and who maintains it, and a
  technical summary. Multi-select tags for user types, access, data types and product type; AI questions
  (model, training versus processing only, sensitive data) that appear only when AI is used; a diagram
  section with tips on what a good diagram shows (diagrams upload as PDF, PNG or JPG only, and the server
  checks the file really is one); a data-flow table of connections with protocols and
  ports; and encryption at rest and in transit. Drafts save at any point, and the server refuses to
  submit until every required answer is in, listing what's missing.
- **Approved solutions catalog** that everyone can browse and filter by product type, data and AI use,
  with each solution's problem, requirements, technical summary and conditions of approval. Requesters
  still see only their own requests; the catalog leaves out findings, comments, files and network details.
- **An optional request assistant** on the form, which checks what's missing, suggests wording and explains
  what reviewers look for. It runs on Groq's free plan with an open-weight model, turns on only when an
  API key is set, and sees only the questions and the draft being edited.
- **Review flags** that point reviewers at risky answers, such as AI training on company data, sensitive
  data reachable from the internet, unencrypted storage or TLS older than 1.2.
- **A configurable checklist** of 21 starter questions across security, authentication, APIs, data,
  cloud, integration, monitoring, resiliency and network segmentation. Admins can add, reweight,
  mark critical, or retire items.
- **Live risk scoring.** Each Pass, Gap or N/A updates a 0 to 100 score that weighs heavier items
  more and scales with data sensitivity.
- **A real workflow:** Draft → Submitted → In review → Changes requested / Approved / Rejected,
  with rules enforced by the server, not just hidden buttons.
- **Approval gates.** A request can't be approved until every item is assessed and no critical item
  has a gap. The app lists exactly what's blocking it.
- **Separation of duties.** Nobody can review or approve their own request, admins included.
- **Audit trail** of every change, decision, finding, comment and file.
- **Live updates** over WebSockets: when someone changes a request you're looking at, the page refreshes
  and tells you who did it.
- **Role-based access** with JWT: submitters see only their own requests (plus the approved catalog); reviewers see everything;
  admins also manage the checklist and people.
- **Dashboard** with open work, average time to decision, risk distribution and the most common gap areas.
- **Search, filter and sort** by text, status, risk and assignment, with filters kept in the URL.

## Tech stack

| Layer | Technology |
| --- | --- |
| Frontend | React 19 (JavaScript), React Router, Tailwind CSS 4, Vite, STOMP over WebSocket |
| Backend | Java 21, Spring Boot 4, Spring Security (JWT resource server), Spring Data JPA, Spring WebSocket |
| Database | PostgreSQL 16 with Flyway migrations |
| Testing | JUnit 5, AssertJ, MockMvc, Testcontainers, Vitest, React Testing Library, Playwright |
| DevOps | Docker, docker compose, nginx, GitHub Actions, GitHub Container Registry |
| Deploy targets | Free demo on Render + Neon Postgres (one container, [`render.yaml`](render.yaml)); AWS ECS Fargate + RDS, or Azure Container Apps + Azure Database for PostgreSQL; Vercel for the frontend |
| API docs | OpenAPI 3 with Swagger UI |

## Architecture

```mermaid
flowchart LR
    subgraph Browser
        UI[React app]
    end
    subgraph Web["web container (nginx)"]
        Static[Static build]
    end
    subgraph API["api container (Spring Boot)"]
        Sec[JWT security filter]
        REST[REST controllers]
        WS[STOMP endpoint /ws]
        Svc[Services: workflow policy, risk calculator, approval gate]
        Bus[(In-memory broker)]
        Pub[After-commit event publisher]
    end
    DB[(PostgreSQL)]

    UI -- "HTTPS /api" --> Static
    UI -- "WebSocket /ws" --> Static
    Static -- proxy --> Sec --> REST --> Svc --> DB
    Static -- proxy --> WS --> Bus
    Svc -- "domain event" --> Pub -- "only after commit" --> Bus -- "push: request changed" --> UI
```

How a change flows: a reviewer marks an item as a gap → `ReviewService` saves the finding, recalculates
the risk score and writes an audit event in one transaction → after the transaction commits, a
`RequestChangedEvent` goes to the STOMP broker → every reviewer, and the request's submitter, gets a small
notice → their screens refetch over REST, which applies the normal access rules.

### Workflow

```mermaid
stateDiagram-v2
    [*] --> Draft
    Draft --> Submitted: submit (owner)
    Submitted --> InReview: start review (any reviewer except the owner)
    InReview --> ChangesRequested: request changes (assigned reviewer, note required)
    ChangesRequested --> Submitted: resubmit (owner)
    InReview --> Approved: approve (all items assessed, no critical gaps)
    InReview --> Rejected: reject (note required)
    Approved --> [*]
    Rejected --> [*]
```

### Risk score

```
base  = 100 × (weight of items marked Gap) ÷ (weight of items marked Pass or Gap)
score = min(100, base × sensitivity)      sensitivity: Public 0.5, Internal 0.75, Confidential 1.0, Restricted 1.25
level = Low < 25 ≤ Medium < 50 ≤ High < 75 ≤ Critical     (any critical gap → at least High)
```

N/A items drop out entirely, so a review isn't penalized for questions that don't apply.

## Screenshots

| | |
| --- | --- |
| ![Review checklist](docs/screenshots/04-review-checklist.png) Review checklist with live score and approval blockers | ![Requests](docs/screenshots/03-requests.png) Search and filter |
| ![Live update](docs/screenshots/06-live-update.png) Another user's change arrives live | ![Approved request](docs/screenshots/05-request-approved.png) Decision note on an approved request |
| ![New request](docs/screenshots/07-new-request.png) Submitting a request | ![Checklist admin](docs/screenshots/08-admin-checklist.png) Admins manage the checklist |

## Run it locally

You need Docker. Then:

```bash
git clone <this repo>
cd archreview
docker compose up --build
```

Open http://localhost:3000. The first start loads demo data. Use the buttons on the sign-in page, or:

| Role | Email | Password |
| --- | --- | --- |
| Submitter | alex@example.com, taylor@example.com | `Demo123!` |
| Reviewer | jordan@example.com, sam@example.com | `Demo123!` |
| Admin | admin@example.com | `Demo123!` |

Swagger UI is at http://localhost:8080/swagger-ui.html. Sign in through `POST /api/auth/login`, then
paste the token into **Authorize**.

To start with an empty database instead, run `SPRING_PROFILES_ACTIVE= docker compose up --build`.

### Developing without Docker for the app

```bash
# PostgreSQL only
docker compose up -d db

# API on :8080 with demo data (Java 21)
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=demo   # or: mvn spring-boot:run ...

# React on :5173, proxying /api and /ws to :8080
cd frontend && npm install && npm run dev
```

## Tests

| Suite | Command | What it covers |
| --- | --- | --- |
| Backend unit | `cd backend && mvn test` | 45 tests: risk scoring, workflow rules and separation of duties, approval gate, file-name and file-type rules, database URL parsing |
| Backend integration | `cd backend && mvn verify` | 32 tests against a real PostgreSQL in Docker (Testcontainers): auth, full review lifecycle, permissions, optimistic locking, search, dashboard, checklist admin, attachments, a real STOMP client checking who receives live updates, and the bundled app's page routing |
| Frontend | `cd frontend && npm test` | 27 tests with Vitest and React Testing Library: API client, sign-in, request list filters, review checklist, request actions and live updates |
| End to end | see [`e2e/smoke.mjs`](e2e/smoke.mjs) | Chromium against the full docker compose stack: signs in as each role, filters, records findings, approves, and checks live updates between two browsers |

`mvn verify` also writes a JaCoCo coverage report to `backend/target/site/jacoco` (86% of backend lines and 74% of branches covered).

## CI/CD

[GitHub Actions](.github/workflows/ci.yml) runs on every push and pull request:

1. **Backend:** compiles and runs the unit and integration tests (Testcontainers uses the runner's Docker).
2. **Frontend:** lint, tests, production build.
3. **End to end:** builds both images, starts the whole stack with docker compose, waits for health
   checks, and runs the Playwright smoke test. Screenshots are uploaded as an artifact.
4. **Free-hosting image:** builds the single-container image from [`deploy/render`](deploy/render/Dockerfile),
   runs it with 512 MB of memory like a free instance, and runs the same browser smoke test against it.
5. **Publish:** on `main`, pushes `api` and `web` images to GitHub Container Registry, tagged with the commit SHA.

[![Deploy to Render](https://render.com/images/deploy-to-render-button.svg)](https://render.com/deploy?repo=https://github.com/MuhammedFade/archreview)

The free live demo deploys from [`render.yaml`](render.yaml) with a free Neon database; see
[docs/DEPLOYMENT.md](docs/DEPLOYMENT.md#free-live-demo-render--neon). A separate, manually started [Deploy workflow](.github/workflows/deploy.yml) ships the API to AWS ECS or
Azure Container Apps and the frontend to Vercel. See [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

## Design decisions

- **The server decides what you can do.** Each request comes back with `allowedActions` and `permissions`
  computed by `WorkflowPolicy`, so the UI never guesses, and every endpoint re-checks the same rules.
  The policy has no database dependency, which keeps every rule unit-testable.
- **Events only after commit.** Live updates use `@TransactionalEventListener(AFTER_COMMIT)`, so a change
  that fails validation or rolls back never shows up on anyone's screen. Events carry ids, not content;
  clients refetch through the REST API, which enforces access rules.
- **Optimistic locking.** `@Version` on requests plus an explicit version check on edits means two people
  editing at once get a clear 409 instead of silently overwriting each other.
- **No information leaks through ids.** A submitter asking for someone else's request gets 404, not 403.
- **Roles are re-read from the database** on every request, so promoting or demoting someone takes effect
  immediately rather than when their token expires.
- **Retire, don't delete.** Checklist items are deactivated so past findings keep pointing at the question
  that was actually asked.
- **Uploads are treated as hostile.** File types come from an extension allow-list, never the client's
  content type; names are stripped of paths; downloads are always `Content-Disposition: attachment` with `nosniff`.
- **Problem details everywhere.** Errors use RFC 9457 `ProblemDetail`, with `reasons` and `fields` when useful,
  so the UI can show exactly what's wrong.

## Project layout

```
backend/            Spring Boot API
  src/main/java/com/archreview/
    auth/           register, login, JWT issuing
    request/        review requests, search, comments, transitions
    workflow/       WorkflowPolicy state machine (pure Java)
    review/         checklist, findings, RiskCalculator, ApprovalGate
    attachment/     file upload and download
    audit/          append-only audit trail
    realtime/       STOMP auth and after-commit broadcasting
    dashboard/      portfolio metrics
    seed/           demo data (profile "demo")
  src/main/resources/db/migration/   Flyway schema and default checklist
frontend/           React app (Vite, JavaScript, Tailwind)
e2e/                Playwright smoke test
deploy/             Render single-container image, AWS ECS and Azure Container Apps templates
render.yaml         Render Blueprint for the free live demo
docs/               deployment guide and screenshots
```

## What's next

- Email or Slack notifications when a request is assigned or decided
- Review templates per request type (SaaS vendor, internal service, data integration)
- Shared message broker (RabbitMQ STOMP relay) so the API can scale past one instance
- Export a completed review as a PDF for audit evidence

## License

[MIT](LICENSE)
