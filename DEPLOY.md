# Deploy WGMS with Docker

This guide runs the full stack on a Linux server:

- **MySQL 8** — database
- **Backend** — Spring Boot API + embedded WhatsApp bridge (Node + Chromium)
- **Frontend** — Vue dashboard behind nginx

## Requirements

- Docker Engine 24+ and Docker Compose v2
- At least **2 GB RAM** (Chromium for WhatsApp needs memory; `shm_size: 512mb` is set)
- Open port **80** (or set `HTTP_PORT` in `.env`)

## 1. Prepare the server

```bash
git clone <your-repo-url> wgms
cd wgms
cp .env.example .env
```

Edit `.env` and set strong values for:

- `MYSQL_ROOT_PASSWORD`
- `MYSQL_PASSWORD`
- `JWT_SECRET` (32+ random characters)
- `INGEST_API_KEY`

## 2. Build and start

```bash
docker compose up -d --build
```

First start can take several minutes (Maven build + npm install + Chromium).

Check status:

```bash
docker compose ps
docker compose logs -f backend
```

## 3. Open the app

- Dashboard: `http://<server-ip>/`
- API health: `http://<server-ip>/api/auth/health` (via nginx proxy)
- Default login: **admin** / **Admin@1234** — change passwords after first login

## 4. WhatsApp QR code

1. Log in to the dashboard.
2. Go to **Groups** → **WhatsApp Connection**.
3. Scan the QR code with WhatsApp on your phone (Linked devices).
4. Create a monitoring card and link a group → **Sync now**.

Session data is stored in the Docker volume `wgms_data` (`/data/wwebjs_auth`). Do not delete this volume unless you want to re-link WhatsApp.

## Publish images to a registry

Build and tag on your machine or CI:

```bash
docker build -f docker/Dockerfile -t your-registry/wgms-backend:1.0.0 .
docker build -f frontend/Dockerfile -t your-registry/wgms-frontend:1.0.0 ./frontend

docker push your-registry/wgms-backend:1.0.0
docker push your-registry/wgms-frontend:1.0.0
```

On the server, set in `.env`:

```env
WGMS_IMAGE=your-registry/wgms-backend:1.0.0
WGMS_FRONTEND_IMAGE=your-registry/wgms-frontend:1.0.0
```

Then pull and start without rebuilding:

```bash
docker compose pull
docker compose up -d
```

## Useful commands

```bash
# Restart after code/config change
docker compose up -d --build

# Stop
docker compose down

# Stop and remove database (destructive)
docker compose down -v

# Backend logs (includes WhatsApp bridge)
docker compose logs -f backend
```

## Data volumes

| Volume       | Purpose                                      |
|-------------|-----------------------------------------------|
| `mysql_data` | MySQL database files                          |
| `wgms_data`  | WhatsApp session, media files, bridge log     |

## Troubleshooting

**Backend unhealthy / keeps restarting**

- Check logs: `docker compose logs backend`
- Ensure MySQL is healthy: `docker compose ps`
- First boot needs ~2 minutes for Spring + bridge startup.

**QR code never appears**

- Bridge needs Chromium: confirm `WGMS_BRIDGE_ENABLED=true`
- Increase server RAM or `shm_size` in `docker-compose.yml`

**Schema errors on existing MySQL volume**

- Fresh install only runs `docker/init.sql` on first MySQL start.
- If you upgraded from an old compose file, either migrate manually or reset: `docker compose down -v` (loses data).

**HTTPS**

Put nginx, Caddy, or Traefik in front of the host and proxy to port `HTTP_PORT`. Terminate TLS at the reverse proxy.
