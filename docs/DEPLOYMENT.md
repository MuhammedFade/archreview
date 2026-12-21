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

## What the API needs

| Variable | Example | Notes |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod` | The `prod` profile has no secret defaults, so a missing value stops startup. |
| `DATABASE_URL` | `jdbc:postgresql://host:5432/archreview?sslmode=require` | Flyway creates and migrates the schema on startup. |
| `DATABASE_USER`, `DATABASE_PASSWORD` | | Keep the password in Secrets Manager or Key Vault. |
| `JWT_SECRET` | 48+ random characters | `openssl rand -base64 48` |
| `ALLOWED_ORIGINS` | `https://archreview.vercel.app` | Comma-separated. Used for CORS and the WebSocket handshake. |
| `SWAGGER_ENABLED` | `false` | Set `true` to expose `/swagger-ui.html`. |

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

## Demo data

Starting the API with the `demo` profile as well (`SPRING_PROFILES_ACTIVE=prod,demo`) loads five sample
users and eight requests into an empty database. Leave it off for real use.
