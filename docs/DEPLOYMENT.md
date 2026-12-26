# Deploying ArchReview

The app is three pieces: a static React build, a Spring Boot container, and PostgreSQL.
Everything below is ready to use, but nothing deploys on its own: the
[Deploy workflow](../.github/workflows/deploy.yml) runs only when you start it from the Actions tab.

```
Browser ──▶ Vercel (React build)
   │
   └── HTTPS + WebSocket ──▶ API container (AWS ECS Fargate or Azure Container Apps)
                                   │
                                   └──▶ Managed PostgreSQL (Amazon RDS or Azure Database for PostgreSQL)
```

## Free live demo (Render + Neon)

The cheapest way to put the demo online: **$0 a month** on both free plans.

```
Browser ──▶ Render free web service (one container: React build + Spring Boot API, same URL)
                         │
                         └──▶ Neon free PostgreSQL
```

- **[`render.yaml`](../render.yaml)** is a Render Blueprint for one free web service built from
  [`deploy/render/Dockerfile`](../deploy/render/Dockerfile). That image bundles the React build into the
  Spring Boot jar, so the app and the API share one URL: no CORS setup and no API URL to configure.
- **Neon** hosts the database. Render's own free PostgreSQL is deleted 30 days after it's created; Neon's
  free plan keeps the data and sleeps when idle.
- `DATABASE_URL` takes Neon's connection string as is (`postgresql://user:password@host/db?sslmode=require`).
  The API turns it into a JDBC URL and credentials at startup.
- Profiles `prod,render,demo`: no secret defaults, CORS limited to the service's own URL
  (`RENDER_EXTERNAL_URL`), a 3-connection pool that lets Neon sleep, and demo data loaded into an empty
  database. Render generates `JWT_SECRET`.
- The JVM is sized for 512 MB (about 265 MB in use in local testing). CI runs this image with a
  512 MB limit and clicks through it with Playwright.

What free hosting means for visitors: Render puts a free service to sleep after 15 minutes without
traffic, and the next visit shows Render's loading screen for about a minute while it starts. Moving the
service to Render's smallest paid instance ($7 a month) keeps it awake; nothing else changes.

### Steps

1. **Neon:** create a free project (Postgres 16 if offered, region AWS US West 2 / Oregon, next to
   Render's Oregon region). Open **Connect** and copy the connection string.
2. **Render:** open the [Deploy to Render](https://render.com/deploy?repo=https://github.com/MuhammedFade/archreview)
   link (or New ▸ Blueprint and pick this repo). Paste the Neon string into `DATABASE_URL` and apply.
3. Wait for the first build (several minutes). The service's URL, like `https://archreview.onrender.com`,
   is the demo link. Sign in with the demo buttons.

Pushes to `main` that touch the app redeploy automatically. Doc-only changes don't, which saves free
build minutes.

## What the API needs

| Variable | Example | Notes |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod` | The `prod` profile has no secret defaults, so a missing value stops startup. |
| `DATABASE_URL` | `jdbc:postgresql://host:5432/archreview?sslmode=require` | Flyway creates and migrates the schema on startup. |
| `DATABASE_USER`, `DATABASE_PASSWORD` | | Keep the password in Secrets Manager or Key Vault. |
| `JWT_SECRET` | 48+ random characters | `openssl rand -base64 48` |
| `ALLOWED_ORIGINS` | `https://archreview.vercel.app` | Comma-separated. Used for CORS and the WebSocket handshake. |
| `SWAGGER_ENABLED` | `false` | Set `true` to expose `/swagger-ui.html`. |
| `ASSISTANT_API_KEY` | | Optional. Turns on the request assistant. See below. |
| `ASSISTANT_BASE_URL`, `ASSISTANT_MODEL` | `https://api.groq.com/openai/v1`, `openai/gpt-oss-20b` | Optional. Any OpenAI-compatible chat API. |
| `ASSISTANT_DAILY_LIMIT_PER_USER` | `20` | Optional. Questions each person can ask per day. |

Health checks: `/actuator/health/liveness` and `/actuator/health/readiness`.

Live updates use an in-memory STOMP broker, so run **one** API instance until a shared broker
(for example RabbitMQ with Spring's STOMP broker relay) is added. Both templates are set up that way.

## Option A: AWS (ECS Fargate + RDS)

1. Create an RDS PostgreSQL 16 instance and a database named `archreview`.
2. Store the database password and a JWT secret in Secrets Manager.
3. Create an ECR repository, an ECS cluster, and a Fargate service behind an Application Load Balancer.
   ALBs pass WebSockets through without extra settings; set the target group health check to
   `/actuator/health/readiness`.
4. Fill in the account id, ARNs and URLs in [`deploy/aws/ecs-task-definition.json`](../deploy/aws/ecs-task-definition.json).
5. Create an IAM role that GitHub Actions can assume through OpenID Connect, with permission to push to ECR and update the service.
6. In the GitHub repo settings, add the secret `AWS_DEPLOY_ROLE_ARN` and the variables
   `AWS_REGION`, `ECR_REPOSITORY`, `ECS_CLUSTER` and `ECS_SERVICE`.

A cheaper alternative for a demo is one EC2 instance running `docker compose` with
`SPRING_PROFILES_ACTIVE=prod` and the values above in an `.env` file.

## Option B: Azure (Container Apps + Azure Database for PostgreSQL)

1. Create a flexible server for PostgreSQL 16 and an `archreview` database.
2. Put the database password and JWT secret in Key Vault.
3. Create an Azure Container Registry and a Container Apps environment, then create the app from
   [`deploy/azure/containerapp.yaml`](../deploy/azure/containerapp.yaml) after replacing the `<...>` values.
   Grant the app's managed identity `AcrPull` and Key Vault secret read access.
4. Add the secrets `AZURE_CLIENT_ID`, `AZURE_TENANT_ID`, `AZURE_SUBSCRIPTION_ID` and the variables
   `ACR_NAME`, `CONTAINER_APP_NAME` and `AZURE_RESOURCE_GROUP` to the GitHub repo.

## Frontend on Vercel

1. Import the repo in Vercel and set the root directory to `frontend`. [`vercel.json`](../frontend/vercel.json)
   handles the build and client-side routes.
2. Set `VITE_API_BASE_URL` to the API's public URL, for example `https://api.archreview.example.com`.
   The WebSocket URL is derived from it. Set `VITE_DEMO_MODE=false` to hide the demo sign-in buttons.
3. Add the Vercel URL to the API's `ALLOWED_ORIGINS`.
4. For deploys from GitHub Actions, add the secrets `VERCEL_TOKEN`, `VERCEL_ORG_ID` and `VERCEL_PROJECT_ID`.

## Request assistant (optional, free)

The new-request form can show an **Ask the assistant** panel that checks what's missing, suggests
wording and explains what reviewers look for. It is off until you set `ASSISTANT_API_KEY`.

The defaults use [Groq's free plan](https://console.groq.com/docs/rate-limits) with the open-weight
`openai/gpt-oss-20b` model. It needs a Groq account and an API key. Groq's rate limits page listed
100 requests a day, 10 a minute and 8,000 tokens a minute for this model in December 2026, so it suits
a demo, not a team. When the limit is hit, the assistant says so and the rest of the
app carries on. `ASSISTANT_DAILY_LIMIT_PER_USER` (default 20) stops one person from using it all.

1. Sign in at [console.groq.com](https://console.groq.com) and create an API key.
2. In Render, open the `archreview` service, then **Environment**, and add `ASSISTANT_API_KEY` with the key.
   The service redeploys and the panel appears on the request form.

What is sent: the questions typed in the panel and the draft being edited (its text fields and
answers). Nothing else: no other requests, files, comments or reviewer notes. Groq's
[data page](https://console.groq.com/docs/your-data) says it doesn't keep inference requests by default,
apart from temporary logs for reliability and abuse checks, kept up to 30 days, which you can turn off
in its Data Controls settings. The panel tells users not to paste passwords, keys or customer data.

To use another provider, set `ASSISTANT_BASE_URL` and `ASSISTANT_MODEL` too, for example OpenRouter's
free models (`https://openrouter.ai/api/v1`, a model ending in `:free`, 50 requests a day without
credit). Check each provider's terms: some free tiers, such as Gemini's, may use what you send to
improve their products. Set `ASSISTANT_REASONING_EFFORT=` (empty) for models that don't take a
reasoning effort.

## Demo data

Starting the API with the `demo` profile as well (`SPRING_PROFILES_ACTIVE=prod,demo`) loads five sample
users and eight requests into an empty database. Leave it off for real use.
