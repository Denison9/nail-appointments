# Nail Appointments

Appointment scheduling backend for nail salons, from a single technician working from home up to a shop with several technicians.

## The problem

Today the technicians book appointments over the phone and write them in a paper notebook. With two technicians sharing one notebook, double bookings have happened. Service lengths vary a lot (40 minutes to about 2 hours), so finding a free slot means calculating end times in your head while the client is on the line. Changes and cancellations turn the notebook into a mess.

The goal of v1: while on the phone, a technician can book an appointment from her phone in under a minute, **with double bookings made impossible**, see the day's appointments, and cancel without losing the record.

It is built for two real users: my mother's salon (2 technicians, phone only) and a friend who works alone from home.

## Status

Work in progress. The v1 pilot is deployed on Azure, set up for the first salon. Design: [`docs/design.md`](docs/design.md) (in Greek).

The table describes the code in this repository. The deployed pilot may be on an earlier version.

| Done |
|---|
| Login (JWT) |
| Create, list and cancel appointments |
| Available time slots for a service |
| Reschedule an appointment |
| Search, create and edit clients |
| Mobile-first web frontend |
| Swagger / OpenAPI docs (`dev` profile only) |
| Pilot deployment with HTTPS and daily backups |

## Screenshots

Demo data, phone-sized screen.

| Day list | New appointment | Reschedule |
|---|---|---|
| ![Appointments of a day](docs/images/day-list.jpg) | ![New appointment form with available times](docs/images/new-appointment.jpg) | ![Reschedule form with available times](docs/images/reschedule.jpg) |

## Tech stack

Java 25 · Spring Boot 4.2 · Spring Data JPA (Hibernate) · PostgreSQL 18 · Flyway · Spring Security with JWT (OAuth2 Resource Server) · springdoc-openapi · Docker Compose · Caddy · Azure · JUnit 5 + Mockito

## Key design decisions

**The database itself blocks double bookings.** The service checks for overlaps first, but two requests at the same moment could both pass that check. A PostgreSQL exclusion constraint (`btree_gist`) rejects two active appointments of the same technician whose time ranges overlap, so the rule holds even under concurrency. The violation is mapped to a `409 Conflict`.

**Cancelled appointments are kept, not deleted.** A cancellation changes the status, so the history stays visible and the slot becomes free again (the constraint only applies to active appointments).

**Rescheduling is one transaction, all or nothing.** It cancels the old appointment and books the new one together. If the new time is rejected, everything rolls back and the old appointment stays active, so the client never loses her slot.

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
| POST | `/api/appointments/{id}/reschedule` | Move an appointment to a new time |
| GET | `/api/availability` | Available start times of a technician for a duration |
| GET | `/api/clients` | Search clients |
| POST | `/api/clients` | Create a client |
| PUT | `/api/clients/{id}` | Edit a client's name and phone |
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

Swagger UI is at http://localhost:8080/swagger-ui.html, also only with the `dev` profile. Log in through `/api/auth/login`, then paste the token into **Authorize**.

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

The tests need the Docker PostgreSQL running. They use a separate `nails_test` database, created automatically on the first `docker compose up`. They cover the booking rules, the overlap constraint, available times, rescheduling, concurrent cancellation, authentication and the controllers.

## About the code

The design and the decisions are mine, and I wrote the core of the backend: the domain model, the booking rules, the overlap constraint, JWT login and the rescheduling service. I used Claude as a mentor and code reviewer, and it also wrote parts of the backend: a review round of fixes and features committed under its name (such as optimistic locking and the injected clock), most of the available-times feature, client editing (endpoint and form), the Swagger setup, and some of the tests. The web frontend (`src/main/resources/static`) and the deployment files (Dockerfile, production Compose, Caddy, backup script) were written with AI help.
