# syntax=docker/dockerfile:1.7

# ---- build ----
FROM node:22-alpine AS build
WORKDIR /src
COPY package.json package-lock.json ./
# Optional: behind a TLS-inspecting proxy, pass its CA with --secret id=ca,src=proxy-ca.crt
RUN --mount=type=secret,id=ca,required=false \
    if [ -f /run/secrets/ca ]; then export NODE_EXTRA_CA_CERTS=/run/secrets/ca; fi; \
    npm ci --no-audit --no-fund
COPY . .
# Empty means "same origin": nginx below proxies /api and /ws to the backend.
ARG VITE_API_BASE_URL=""
ARG VITE_DEMO_MODE="true"
ENV VITE_API_BASE_URL=${VITE_API_BASE_URL} VITE_DEMO_MODE=${VITE_DEMO_MODE}
RUN npm run build

# ---- serve ----
FROM nginx:1.29-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /src/dist /usr/share/nginx/html
EXPOSE 80
HEALTHCHECK --interval=10s --timeout=3s --start-period=10s --retries=5 CMD wget -qO- http://127.0.0.1/healthz || exit 1
