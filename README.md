# DevClimb Nexus

> **Version:** `1.0.0-stable` · **Live:** [nexus.devclimb.online](https://nexus.devclimb.online) · English | [Tiếng Việt](README-vn.md)

## Overview

**DevClimb Nexus** is a community-driven competitive programming and social learning platform. It brings together coding puzzles, automated code evaluation, programming contests, and community discussions in one place.

DevClimb Nexus is the next-generation, community-centered evolution of the original DevClimb project—expanding from standalone problem solving into self-governed communities where members manage puzzle libraries, host contests, and collaborate through rich discussions.

## Features

- **Puzzles & Automated Judging**
  - Solve programming puzzles in an interactive CodeMirror 6 workspace supporting multiple languages (Java, JavaScript, Python, PHP, and more).
  - Run and submit solutions against sample and hidden testcases evaluated via Judge0.
  - Participate in puzzle-specific discussions unlocked after solving.
- **Programming Contests**
  - Browse upcoming and active contests across communities.
  - Register, solve contest puzzle sets, and track standings on contest leaderboards.
- **Communities & Moderation**
  - Create and explore public or private communities with custom roles and granular permissions (`CommunityPermission`).
  - Pin important posts, manage members, issue warnings/bans, and handle user ban appeals.
- **Rich Text & Social Interactions**
  - Compose posts and descriptions with a Tiptap Rich Text Editor supporting `@mention`, `#tag`, inline formatting, code blocks, and image/file attachments (Cloudflare R2).
  - React to posts, follow users, subscribe to user/community notifications, and receive real-time alerts via Server-Sent Events (SSE).
  - View user profiles with activity heatmaps, breakdown charts, and customize Light/Dark themes in Settings.
- **Personalized Home Feed & Administration**
  - Explore a weighted, personalized home recommendation feed combining posts, puzzles, communities, and people (PostgreSQL + Neo4j graph sync), with an optional `?debug=true` Clear-Glass scoring breakdown.
  - Manage users, communities, reports, appeals, system announcements, and maintenance mode from the admin dashboard.

## Screenshots

### Landing Page
![Landing Page](DOCS/screenshots/landing.png)

### Login & Registration
![Login Page](DOCS/screenshots/login.png)

### Authenticated Views

#### Home Feed (`/home`)
![Home Feed](DOCS/screenshots/home.png)

#### Puzzle Solve Workspace (`/puzzle/:id`)
![Puzzle Solve Workspace](DOCS/screenshots/puzzle-solve.png)

#### Community Feed & Inline Editor (`/community/:name`)
![Community Page](DOCS/screenshots/community.png)

#### Contests Catalog (`/contests`)
![Contests Catalog](DOCS/screenshots/contests.png)

#### User Profile (`/user/:id`)
![User Profile](DOCS/screenshots/profile.png)

#### Profile & Account Settings (`/settings`)
![Profile & Account Settings](DOCS/screenshots/settings.png)

## How to Use

1. **Sign in**: Open `/login` and sign in or register using Email/Password (email verification required), Google, or GitHub via Firebase Authentication.
2. **Explore Home & Communities**: Visit `/home` for personalized recommendations, or go to `/explore/communities` to browse and join communities.
3. **Post & Discuss**: Inside a community (`/community/:name`), use the inline Rich Text Editor to write posts with `@mentions`, `#tags`, code blocks, and attachments.
4. **Solve Puzzles**: Open any puzzle (`/puzzle/:id`), write your solution in the code editor, run tests, and submit.
5. **Compete in Contests**: Check `/contests` or a community's **Contests** tab to join a contest and track rankings.
6. **Customize Profile & Theme**: Open `/settings` to update your display name, bio, avatar, banner, or switch between Light and Dark themes.

## Setup and Installation

### Prerequisites
- **Java Development Kit (JDK) 21** (Maven Wrapper `./mvnw` is included; no separate Maven install required)
- **Node.js & npm**
- **PostgreSQL** database (e.g., Aiven PostgreSQL)
- **Neo4j** & **Kafka** *(optional for local dev; Neo4j is excluded by default in `application.properties.example` until configured—see [kafka-bridge/](kafka-bridge/))*

### External Services
- **Firebase Authentication**: Required for user login and backend Bearer ID token verification.
- **Cloudflare R2**: Required for presigned image/file uploads.
- **Judge0**: Required for code execution (`https://ce.judge0.com` is configured by default).

### 1. Backend Configuration & Run

1. Copy [backend/src/main/resources/application.properties.example](backend/src/main/resources/application.properties.example) to `backend/src/main/resources/application.properties` (gitignored).
2. Place your PostgreSQL CA certificate (`ca.pem`) and Firebase Admin credentials (`firebase-service-account.json`) inside `backend/src/main/resources/`.
3. Fill in the required values in `application.properties` *(never commit secrets)*:
   - **Database** (`spring.jpa.hibernate.ddl-auto=none` — schema is managed externally): `spring.datasource.url`, `spring.datasource.username`, `spring.datasource.password`
   - **Firebase**: `firebase.service-account-file`, `firebase.api-key`, `firebase.auth-domain`, `firebase.project-id`, `firebase.storage-bucket`, `firebase.messaging-sender-id`, `firebase.app-id`
   - **CORS**: `application.cors.allowed-origin` (defaults to `http://localhost:5173`)
   - **Cloudflare R2**: `r2.account-id`, `r2.access-key-id`, `r2.secret-access-key`, `r2.bucket`, `r2.public-base-url`
   - **Judge0**: `judge0.base-url`, `judge0.auth-token` (optional for `ce.judge0.com`)
4. Start the backend server (`http://localhost:8080`):
   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```

### 2. Frontend Configuration & Run

1. Create `frontend/.env.local` and supply your Firebase web app config:
   ```env
   VITE_FIREBASE_API_KEY=your_api_key
   VITE_FIREBASE_AUTH_DOMAIN=your_project.firebaseapp.com
   VITE_FIREBASE_PROJECT_ID=your_project_id
   VITE_FIREBASE_STORAGE_BUCKET=your_storage_bucket
   VITE_FIREBASE_MESSAGING_SENDER_ID=your_sender_id
   VITE_FIREBASE_APP_ID=your_app_id
   ```
2. Install dependencies and start the Vite dev server (`http://localhost:5173`, automatically proxying `/api` to `http://localhost:8080` per [frontend/vite.config.js](frontend/vite.config.js)):
   ```bash
   cd frontend
   npm install
   npm run dev
   ```

### 3. Production Deployment Reference
Deployment manifests and environment templates are located in [deploy/docker-compose.yml](deploy/docker-compose.yml), [deploy/.env.example](deploy/.env.example), and [deploy/backend.env.example](deploy/backend.env.example).

## Documentation

## Tech Stack

| Layer | Technologies & Roles |
|---|---|
| **Frontend** | **Vue 3**, **Vite**, **Pinia**, **Vue Router** (SPA/CSR); **Axios** & **@microsoft/fetch-event-source** (REST & SSE); **Tiptap** (Rich Text Editor); **CodeMirror 6** (code editor); **Chart.js** / **vue-chartjs** & **vue3-calendar-heatmap** (analytics); **GSAP** (landing animations); **Firebase JS SDK** (auth); **Vitest** & **Vue Test Utils** (testing) |
| **Backend** | **Java 21**, **Spring Boot 4.1.2**, **Spring Security**, **Spring Data JPA**, **Spring Data Neo4j**, **Firebase Admin SDK** (token verification), **AWS S3 SDK** (Cloudflare R2 presigned URLs), **Judge0** (code judging), **JUnit 5** / **Mockito** / **Selenium + TestNG** (testing) |
| **Data & Infra** | **PostgreSQL**, **Neo4j** (graph recommendations), **Kafka Bridge** ([kafka-bridge/](kafka-bridge/)), **Docker Compose**, **Caddy**, **Cloudflare Tunnel** ([deploy/](deploy/)) |

## Contributors

- **Trần Duy Linh** — [@linhtdts02636-hash](https://github.com/linhtdts02636-hash)
- **Trần Anh Khoa** — [@JackMarines](https://github.com/JackMarines)
- **Nguyễn Trịnh Thái Hưng** — [@hungnttts02445-svg](https://github.com/hungnttts02445-svg)

**Group:** **LKH Studio** · Licensed under the [MIT License](LICENSE)
