# ActiveConnect

A full-stack fitness social platform connecting users through group sport events, real-time chat, and community engagement.

## Overview

ActiveConnect lets users organize and join group sport events, chat in real time, manage roles within groups, and get AI-powered coaching feedback. Built as a personal project to explore full-stack architecture, real-time systems, and third-party API integration.

## Tech Stack

**Backend**
- Java 21 / Spring Boot 3
- Spring Security (JWT + OAuth2 dual authentication)
- Spring Data JPA
- WebSocket / STOMP (real-time chat)
- PostgreSQL

**Frontend**
- React 19 / TypeScript
- Vite

**Integrations**
- Google Maps API (event locations)
- Gemini API (AI coaching suggestions)
- Google Health API

## Features

- **Authentication** — dual JWT and OAuth2 flows, secure session handling
- **Real-time chat** — WebSocket/STOMP-based messaging within groups
- **Group management** — role-based access control (RBAC) for group admins/members
- **Sport events** — create and join events with Google Maps integration for location
- **Community posts** — share updates within groups
- **PDF export** — generate and export event roster as PDF
- **AI coaching** — Gemini-powered feedback based on activity data
- **Health data sync** — optional integration with Google Health

## Getting Started

### Prerequisites
- Java 21
- Node.js 18+
- PostgreSQL

### Backend setup

```bash
cd backend
# configure application.properties / .env with your DB credentials and API keys
./mvnw spring-boot:run
```

### Frontend setup

```bash
cd frontend
npm install
npm run dev
```

### Environment variables

Backend and frontend each require their own `.env` (not committed to the repo) with:
- Database connection details
- JWT secrets
- OAuth2 client credentials
- Google Maps / Gemini / Google Health API keys

## Project Status

Actively developed as a personal project. Currently runs locally; not yet deployed to a public environment.

## License

Personal/portfolio project — not currently licensed for reuse.
