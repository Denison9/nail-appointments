# Nail Appointments

Appointment scheduling backend for nail salons, from a single technician working from home up to a shop with several technicians.

## The problem

Today the technicians book appointments over the phone and write them in a paper notebook. With two technicians sharing one notebook, double bookings have happened. Service lengths vary a lot (40 minutes to about 2 hours), so finding a free slot means calculating end times in your head while the client is on the line. Changes and cancellations turn the notebook into a mess.

The goal of v1: while on the phone, a technician can book an appointment from her phone in under a minute, **with double bookings made impossible**, see the day's appointments, and cancel without losing the record.

It is built for two real users: my mother's salon (2 technicians, phone only) and a friend who works alone from home.

## Status

Work in progress. The v1 pilot is deployed on Azure, set up for the first salon. Design: [`docs/design.md`](docs/design.md) (in Greek).

| Done | Next |
|---|---|
| Login (JWT) | Available time slots for a service (in progress) |
| Create, list and cancel appointments | Reschedule an appointment |
| Search and create clients | Swagger / OpenAPI docs |
| Mobile-first web frontend | |
| Pilot deployment with HTTPS and daily backups | |

## Tech stack

Java 25 · Spring Boot 4.2 · Spring Data JPA (Hibernate) · PostgreSQL 18 · Flyway · Spring Security with JWT (OAuth2 Resource Server) · Docker Compose · Caddy · Azure · JUnit 5 + Mockito

## Key design decisions

**The database itself blocks double bookings.** The service checks for overlaps first, but two requests at the same moment could both pass that check. A PostgreSQL exclusion constraint (`btree_gist`) rejects two active appointments of the same technician whose time ranges overlap, so the rule holds even under concurrency. The violation is mapped to a `409 Conflict`.

**Cancelled appointments are kept, not deleted.** A cancellation changes the status, so the history stays visible and the slot becomes free again (the constraint only applies to active appointments).

**Optimistic locking on cancel.** If two technicians act on the same appointment at the same time, the second one gets a `409` instead of silently overwriting the first.

**Every request is scoped to the shop in the token.** A technician can only see and change data of her own shop; the shop id comes from the JWT, never from the request.

**Schema changes only through Flyway migrations.** Hibernate runs with `ddl-auto=validate`, so it checks the schema but never changes it. Demo accounts live in a separate migration folder that only the `dev` and `test` profiles load.

**Time zone is explicit.** An injected `Clock` set to Europe/Athens is used instead of the server's time zone, so behaviour does not change when the app moves to a server elsewhere.

## API

All endpoints except login need `Authorization: Bearer <token>`.

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/auth/login` | Log in, returns a JWT |
| GET | `/api/auth/me` | Current technician |
| GET | `/api/appointments` | Appointments of a day |
| GET | `/api/appointments/{id}` | One appointment |
| POST | `/api/appointments` | Book an appointment |
| POST | `/api/appointments/{id}/cancel` | Cancel an appointment |
| GET | `/api/clients` | Search clients |
| POST | `/api/clients` | Create a client |
| GET | `/api/services` | Active services of the shop |
| GET | `/api/technicians` | Technicians of the shop |

Errors are returned as RFC 9457 Problem Details.

## Run locally

Requirements: JDK 25, Docker.

```bash
# 1. Start PostgreSQL (port 5433, localhost only)
docker compose up -d

# 2. Start the app with demo data
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

On Windows use `.\mvnw` instead of `./mvnw`.

Open http://localhost:8080. The demo accounts are in `src/main/resources/db/seed-dev/V3__seed.sql` (password `test1234`). They exist only with the `dev` profile.

## Deployment

The pilot runs on an Azure VM with Docker Compose ([`docker-compose.prod.yaml`](docker-compose.prod.yaml)). The database is a separate Azure PostgreSQL server.

- **HTTPS:** Caddy is the only container with open ports. It gets the TLS certificate automatically and forwards requests to the app.
- **Image:** the [`Dockerfile`](Dockerfile) builds in two stages. The final image has only the JRE and the app, and runs as a non-root user.
- **Secrets:** they are read from a `.env` file that is never committed ([`.env.example`](.env.example) lists the variables). Compose refuses to start if one is missing.
- **Backups:** a systemd timer runs [`nails-backup`](docker/backup/nails-backup) every day. It dumps the database, checks that the dump is readable and uploads it to Azure Blob Storage. Restoring a production backup into a local database has been tested.

## Tests

```bash
./mvnw test
```

The tests need the Docker PostgreSQL running. They use a separate `nails_test` database, created automatically on the first `docker compose up`. They cover the booking rules, the overlap constraint, concurrent cancellation, authentication and the controllers.

## About the code

The backend, the design and the decisions are mine. I used Claude as a mentor and code reviewer; some fixes from one review round are committed under its name. The web frontend (`src/main/resources/static`) and the deployment files (Dockerfile, production Compose, Caddy, backup script) were written with AI help.
