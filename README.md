# WGMS – WhatsApp Group Monitoring System

Full-stack support intelligence platform built with:
- **Backend**: Java 17 + Spring Boot 3.2 + Spring Security (JWT)
- **Database**: MySQL 8.0
- **NLP Engine**: Python 3.11 + NLTK VADER
- **Frontend**: Vue.js 3 + Vite
- **Infra**: Docker Compose

## Quick Start (Docker — recommended for servers)

```bash
cp .env.example .env
# Edit .env: MYSQL_* passwords, JWT_SECRET, INGEST_API_KEY

docker compose up -d --build
open http://localhost
# Login: admin / Admin@1234
```

See **[DEPLOY.md](DEPLOY.md)** for production deployment, registry push, and troubleshooting.

## How to Ingest WhatsApp Messages

1. Export a WhatsApp group chat: Group → More → Export Chat
2. Drop the `.txt` file into `./ingestion/exports/`
3. The Python ingestion engine picks it up within 5 minutes
4. Messages, sentiment, and tickets appear automatically in the dashboard

## Default Credentials

| User | Username | Password | Role |
|------|----------|----------|------|
| System Manager | admin | Admin@1234 | manager |
| Rahim Ahmed | rahim | Admin@1234 | agent |
| Karim Hossain | karim | Admin@1234 | agent |
| Nusrat Jahan | nusrat | Admin@1234 | agent |
| Sabbir Khan | sabbir | Admin@1234 | agent |

## API Documentation

Swagger UI available at: `http://localhost:8080/swagger-ui.html`

## Architecture

```
WhatsApp Export (.txt)
        ↓
Python Ingestion (every 5 min)
   → NLP: Sentiment + Category
   → Auto Ticket Creation
        ↓
MySQL 8.0 Database
        ↓
Java Spring Boot REST API
        ↓
Vue.js Dashboard (port 80)
```

## Project Structure

```
wgms/
├── docker-compose.yml
├── docker/init.sql
├── backend/          ← Spring Boot
│   ├── src/main/java/com/mimebd/wgms/
│   │   ├── entity/   ← JPA entities
│   │   ├── repository/
│   │   ├── service/
│   │   ├── controller/
│   │   ├── security/ ← JWT
│   │   └── config/
│   └── Dockerfile
├── ingestion/        ← Python NLP
│   ├── main.py
│   ├── nlp_engine.py
│   ├── db_handler.py
│   ├── exports/      ← Drop .txt files here
│   └── Dockerfile
└── frontend/         ← Vue.js
    ├── src/
    │   ├── views/
    │   ├── components/
    │   ├── stores/
    │   └── router/
    └── Dockerfile
```
