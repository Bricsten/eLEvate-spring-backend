# 🎓 Elevate — Learning Management System

> **Elevate** is a powerful, enterprise-grade Learning Management System (LMS) built on top of SCORM technical specifications. Designed for schools, universities, and organizations that need a robust, scalable, and secure platform for managing and delivering digital learning content.

---

## 📋 Table of Contents

- [🌟 Overview](#-overview)
- [🏗️ Architecture](#️-architecture)
- [⚙️ Tech Stack](#️-tech-stack)
- [🚀 Features](#-features)
- [📐 SCORM Compliance](#-scorm-compliance)
- [👥 User Roles](#-user-roles)
- [🛠️ Developer Onboarding](#️-developer-onboarding)
- [🐳 Running with Docker](#-running-with-docker)
- [🔧 Environment Variables](#-environment-variables)
- [📁 Project Structure](#-project-structure)
- [🔐 Authentication & Security](#-authentication--security)
- [🧠 AI Integration](#-ai-integration)
- [📬 API Documentation](#-api-documentation)
- [🗄️ Database & Migrations](#️-database--migrations)
- [⚡ Caching Strategy](#-caching-strategy)
- [📧 Email Service](#-email-service)
- [☁️ File Storage](#️-file-storage)
- [🧪 Testing](#-testing)
- [📦 Deployment](#-deployment)
- [🤝 Contributing](#-contributing)
- [📄 License](#-license)

---

## 🌟 Overview

Elevate LMS is designed with a **SCORM-first** approach, enabling organizations to:

- 📚 Upload and deliver SCORM 1.2 / SCORM 2004 compliant content packages
- 📊 Track learner progress, completion, and assessment scores
- 🏫 Manage multi-role school ecosystems (Teachers, Students, Admins, and more)
- 🔔 Send smart notifications via email and Firebase push notifications
- 🤖 Leverage AI-powered features for course recommendations and content analysis

---

## 🏗️ Architecture

```
┌─────────────────────────────────────────────────────────┐
│                    Client Applications                   │
│           (Web Frontend / Mobile / API Consumers)        │
└────────────────────────┬────────────────────────────────┘
                         │ HTTPS
┌────────────────────────▼────────────────────────────────┐
│               Spring Boot 3.5.x REST API                 │
│           (Tomcat Embedded · Port 8080)                  │
├──────────────┬──────────────┬──────────────┬────────────┤
│   Security   │  Controllers │   Services   │    AI      │
│  (JWT/Firebase)│  (REST API) │ (Business)   │ (Spring AI)│
├──────────────┴──────────────┴──────────────┴────────────┤
│                    Data Layer                            │
├───────────────────────┬─────────────────────────────────┤
│    PostgreSQL 15       │         Redis 7                 │
│  (Primary Database)   │    (Cache / Session Store)      │
└───────────────────────┴─────────────────────────────────┘
```

---

## ⚙️ Tech Stack

| Layer | Technology                  | Version |
|-------|-----------------------------|---------|
| 🖥️ Runtime | Java                        | 21 (LTS) |
| 🌱 Framework | Spring Boot                 | 3.5.x |
| 🗄️ Database | PostgreSQL                  | 15 (Alpine) |
| ⚡ Cache | Redis                       | 7 (Alpine) |
| 🐳 Containerization | Docker + Docker Compose     | Latest |
| 🔐 Auth | JWT + Firebase Auth         | — |
| 🤖 AI | Spring AI (Groq)            | — |
| 📤 File Storage | MinIO                       | — |
| 📧 Email | Resend API (SMTP)           | — |
| 🔄 DB Migrations | Flyway                      | — |
| 🏗️ ORM | Hibernate / Spring Data JPA | 6.x |
| 🔌 Payment | Stripe    API               | — |
| 📦 Build | Maven                       | 3.9.x |

---

## 🚀 Features

### 📚 SCORM Content Management
- ✅ Upload and parse **SCORM 1.2** and **SCORM 2004** packages
- ✅ Extract and serve SCORM manifest (`imsmanifest.xml`)
- ✅ Track learner interactions: `cmi.core.lesson_status`, `cmi.score.raw`, `cmi.suspend_data`
- ✅ Support completion rules (by percentage, by time, by lesson count)
- ✅ Resume learning from last saved state via `cmi.suspend_data`

### 🎓 Course Management
- ✅ Create, update, and publish courses with rich metadata
- ✅ Category, language, and difficulty tagging
- ✅ Estimated duration and due date enforcement
- ✅ Thumbnail uploads via Cloudinary
- ✅ Video and quiz attachments
- ✅ Course completion tracking per learner

### 👨‍🏫 User & Role Management
- ✅ 27 built-in system roles (see [User Roles](#-user-roles))
- ✅ Invitation-based onboarding with expiry tokens
- ✅ Account activation, blocking, and verification flows
- ✅ Failed login tracking with lockout mechanism
- ✅ Last login timestamp recording

### 🔐 Authentication & Authorization
- ✅ JWT Access Tokens + Refresh Token rotation
- ✅ Magic Link authentication (passwordless login)
- ✅ OTP (One-Time Password) verification
- ✅ Firebase Authentication integration
- ✅ Role-based access control (RBAC)

### 🤖 AI-Powered Features (Spring AI + Groq)
- ✅ AI course recommendations
- ✅ Content analysis and summarization
- ✅ Intelligent search and Q&A

### 📬 Notifications
- ✅ Transactional emails via Mailtrap SMTP
- ✅ Firebase Cloud Messaging (FCM) push notifications
- ✅ Invitation emails with secure token links

### ⚡ Performance & Caching
- ✅ Redis-backed caching for sessions and hot data
- ✅ Configurable TTL for cache entries
- ✅ HikariCP connection pooling for PostgreSQL

### 🏦 Payments
- ✅ Stripe integration for course payments and subscriptions

---

## 📐 SCORM Compliance

Elevate follows **SCORM (Sharable Content Object Reference Model)** specifications to ensure interoperability with any SCORM-compliant content authoring tool (Articulate Storyline, Adobe Captivate, iSpring, etc.).

### Supported Standards
| Standard | Support |
|----------|---------|
| SCORM 1.2 | ✅ Full |
| SCORM 2004 (3rd/4th Ed.) | ✅ Full |
| xAPI (Tin Can) 1.0.3 | ✅ Exported-package tracking + LRS forwarding |
| cmi5 | 🔜 Planned |

### Key SCORM Data Model Elements Tracked

```
cmi.core.lesson_status       → passed / failed / completed / incomplete
cmi.core.score.raw           → Raw score (0–100)
cmi.core.score.min           → Minimum score
cmi.core.score.max           → Maximum score
cmi.core.session_time        → Time spent in session
cmi.core.total_time          → Cumulative time spent
cmi.suspend_data             → Bookmarking / resume state
cmi.core.lesson_location     → Last page/slide visited
```

### SCORM Package Upload Flow
```
1. Upload ZIP package → API validates imsmanifest.xml
2. Extract & store assets (Cloudinary / local)
3. Parse learning objectives and structure
4. Serve via SCORM Runtime API (JavaScript bridge)
5. Track and persist CMI data model per learner session
```

---

## 👥 User Roles

Elevate supports a rich multi-role system with **27 built-in roles**:

| # | Role | Description |
|---|------|-------------|
| 1 | `ADMIN` | System administrator |
| 2 | `SUPER_ADMIN` | Super administrator with full access |
| 3 | `PRINCIPAL` | School principal |
| 4 | `VICE_PRINCIPAL` | Vice principal |
| 5 | `SCHOOL_DIRECTOR` | School director |
| 6 | `SECRETARY` | Administrative secretary |
| 7 | `RECEPTIONIST` | Front desk receptionist |
| 8 | `TEACHER` | Classroom teacher |
| 9 | `PROFESSOR` | University-level professor |
| 10 | `HEAD_OF_DEPARTMENT` | Department head |
| 11 | `CLASS_TEACHER` | Class/homeroom teacher |
| 12 | `SUBSTITUTE_TEACHER` | Substitute/supply teacher |
| 13 | `TEACHING_ASSISTANT` | Teaching assistant |
| 14 | `TUTOR` | Private or group tutor |
| 15 | `COUNSELOR` | Student counselor |
| 16 | `LIBRARIAN` | Library staff |
| 17 | `ACCOUNTANT` | Financial accountant |
| 18 | `CASHIER` | Cashier |
| 19 | `IT_STAFF` | IT support staff |
| 20 | `SECURITY` | Security personnel |
| 21 | `NURSE` | School nurse |
| 22 | `JANITOR` | Maintenance/janitorial staff |
| 23 | `DRIVER` | School transport driver |
| 24 | `CANTEEN_STAFF` | Canteen/cafeteria staff |
| 25 | `AUDITOR` | Financial auditor |
| 26 | `EXAMINER` | Exam invigilator/examiner |
| 27 | `GUEST` | Guest/visitor with limited access |

---

## 🛠️ Developer Onboarding

Welcome to the **Elevate** team! 🎉 Follow these steps to get your local environment running.

### ✅ Prerequisites

Make sure you have the following installed:

| Tool | Version | Download |
|------|---------|---------|
| ☕ Java JDK | 21 (LTS) | [Adoptium](https://adoptium.net/) |
| 🐳 Docker Desktop | Latest | [Docker](https://www.docker.com/products/docker-desktop/) |
| 📦 Maven | 3.9+ | [Maven](https://maven.apache.org/) |
| 🖥️ IntelliJ IDEA | Latest | [JetBrains](https://www.jetbrains.com/idea/) (recommended) |
| 🐙 Git | Latest | [Git](https://git-scm.com/) |

### 📥 Step 1 — Clone the Repository

```bash
git clone https://github.com/Elevate-Youth-Mentoring-Inc/eLevate_spring_backend.git
cd eLevate_spring_backend
```

### 🔑 Step 2 — Set Up Environment Variables

```bash
# Copy the example env file
cp .env.properties.example .env.properties

# Open and fill in your values
code .env.properties   # or use any editor
```

> 📌 Ask a senior team member to share the actual credential values for your environment. **Never commit `.env.properties` to version control.**

### 🐳 Step 3 — Start with Docker

```bash
# Build and start all services (API + PostgreSQL + Redis)
docker compose --env-file .env.properties up -d

# Watch the logs
docker logs elevate-api --follow
```

> 💡 The first build may take **15–25 minutes** as Maven downloads dependencies inside Docker.

### 🔍 Step 4 — Verify It's Running

```bash
# Check all containers are healthy
docker ps

# Expected output:
# elevate-api      → Started
# elevate-postgres → Healthy
# elevate-redis    → Healthy
```

Then open your browser or API client:
```
http://localhost:8000/api/v1/
```

### 💻 Step 5 — Run Locally (Without Docker, for development)

```bash
# Start only the infrastructure (DB + Redis)
docker compose --env-file .env.properties up postgres redis -d

# Run the Spring Boot app from IntelliJ or CLI
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

---

## 🐳 Running with Docker

### Start Everything

```bash
docker compose --env-file .env.properties up -d
```

### Stop Everything

```bash
docker compose --env-file .env.properties down
```

### Rebuild After Code Changes

```bash
docker compose --env-file .env.properties up -d --build
```

### View Logs

```bash
# All services
docker compose logs -f

# Specific service
docker logs elevate-api --follow
docker logs elevate-postgres --follow
docker logs elevate-redis --follow
```

### Common Port Conflicts

If you encounter port conflicts, check what's using those ports:

```powershell
# Windows
netstat -ano | findstr :<PORT>
taskkill /PID <PID> /F
```

```bash
# macOS / Linux
lsof -i :<PORT>
kill -9 <PID>
```

---

## 🔧 Environment Variables

Create a `.env.properties` file based on `.env.properties.example`. Below are the key variables:

### 🖥️ Application
```properties
APP_NAME=Elevate LMS
SPRING_PROFILES_ACTIVE=dev        # dev | prod
API_VERSION=v1
SERVER_PORT=8000
```

### 🗄️ Database (PostgreSQL)
```properties
SPRING_DATABASE_HOST=localhost
SPRING_DATABASE_PORT=5432
SPRING_DATABASE_NAME=elevate
SPRING_DATABASE_USERNAME=your_db_user
SPRING_DATABASE_PASSWORD=your_db_password
SPRING_JPA_HIBERNATE_DDL_AUTO=validate   # validate | update | create-drop
```

### ⚡ Redis
```properties
REDIS_HOST=localhost
REDIS_PORT=6379
REDIS_PASSWORD=your_redis_password
REDIS_TTL_MINUTES=30
```

### 🔐 JWT
```properties
JWT_SECRET_KEY=your_jwt_secret_min_256_bits
REFRESH_TOKEN_SECRET_KEY=your_refresh_secret
JWT_ACCESS_TOKEN_EXPIRATION_MS=3600000       # 1 hour
JWT_REFRESH_TOKEN_EXPIRATION_MS=604800000    # 7 days
JWT_MAGIC_LINK_EXPIRATION_TOKEN_MS=900000    # 15 minutes
```

### 🔥 Firebase
```properties
FIREBASE_PROJECT_ID=your_project_id
FIREBASE_PRIVATE_KEY_ID=your_key_id
FIREBASE_PRIVATE_KEY=your_private_key
FIREBASE_CLIENT_EMAIL=firebase@your-project.iam.gserviceaccount.com
FIREBASE_CLIENT_ID=your_client_id
```

### ☁️ Cloudinary
```properties
CLOUDINARY_CLOUD_NAME=your_cloud_name
CLOUDINARY_API_KEY=your_api_key
CLOUDINARY_API_SECRET=your_api_secret
```

### 📧 Mailtrap
```properties
MAIL_TRAP_HOST=sandbox.smtp.mailtrap.io
MAIL_TRAP_PORT=2525
MAIL_TRAP_USERNAME=your_username
MAIL_TRAP_PASSWORD=your_password
MAIL_FROM=noreply@elevate.app
MAIL_FROM_NAME=Elevate LMS
```

### 🤖 Groq AI
```properties
GROQ_API_KEY=your_groq_api_key
```

### 💳 Stripe
```properties
STRIPE_API_KEY=sk_test_your_stripe_key
```

---

## 📁 Project Structure

```
elevate/
├── 📁 src/
│   ├── 📁 main/
│   │   ├── 📁 java/com/scorm/elevate/
│   │   │   ├── 📁 config/              # Spring configs (Security, Firebase, Redis, Flyway, AI)
│   │   │   ├── 📁 controller/          # REST API controllers
│   │   │   ├── 📁 service/             # Business logic layer
│   │   │   ├── 📁 repository/          # Spring Data JPA repositories
│   │   │   ├── 📁 entity/               # JPA entity classes
│   │   │   ├── 📁 dto/                 # Data Transfer Objects (Request/Response)
│   │   │   ├── 📁 security/            # JWT filters, Firebase auth
│   │   │   ├── 📁 exception/           # Global exception handling
│   │   │   └── 📄 ElevateApplication.java
│   │   └── 📁 resources/
│   │       ├── 📁 db/migration/        # Flyway SQL migrations (V1__, V2__, ...)
│   │       ├── 📄 application.yml      # Base config
│   │       ├── 📄 application-dev.yml  # Dev profile overrides
│   │       └── 📄 application-prod.yml # Prod profile overrides
│   └── 📁 test/                        # Unit & integration tests
├── 📄 pom.xml                          # Maven dependencies
├── 📄 Dockerfile                       # Multi-stage Docker build
├── 📄 docker-compose.yml               # Local orchestration
├── 📄 .env.properties                  # 🔒 Local secrets (never commit)
├── 📄 .env.properties.example          # ✅ Template (safe to commit)
└── 📄 README.md
```

---

## 🔐 Authentication & Security

Elevate uses a **multi-layered authentication system**:

### JWT Authentication Flow
```
1. POST /api/v1/auth/login   → Returns accessToken + refreshToken
2. Include header: Authorization: Bearer <accessToken>
3. POST /api/v1/auth/refresh → Rotate refresh token
4. POST /api/v1/auth/logout  → Invalidate tokens
```

### Magic Link Flow (Passwordless)
```
1. POST /api/v1/auth/magic-link  → Sends email with secure link
2. User clicks link              → GET /api/v1/auth/magic-link/verify?token=xxx
3. Returns JWT tokens on success
```

### OTP Flow
```
1. POST /api/v1/auth/otp/send    → Sends OTP to email/phone
2. POST /api/v1/auth/otp/verify  → Verify OTP → returns JWT
```

### Security Features
- 🔒 BCrypt password hashing
- 🚫 Account lockout after failed login attempts
- ⏰ Token expiry enforcement
- 🛡️ CORS protection with configurable allowed origins
- 🔥 Firebase token verification for mobile clients

---

## 🧠 AI Integration

Elevate uses **Spring AI** with the **Groq** inference provider for:

- 📖 **Course Summarization** — Auto-generate course descriptions from content
- 🔍 **Smart Search** — Semantic search across courses and materials
- 💬 **Learning Assistant** — Q&A chatbot for learners
- 📊 **Progress Insights** — AI-generated learner progress reports

### Configuration
```yaml
spring:
  ai:
    openai:
      api-key: ${GROQ_API_KEY}
      base-url: https://api.groq.com/openai
      chat:
        options:
          model: llama3-8b-8192
```

---

## 📬 API Documentation

The API follows **RESTful** conventions under the base path:

```
/api/v1/
```

### Key Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| `POST` | `/auth/login` | Login with credentials |
| `POST` | `/auth/refresh` | Refresh access token |
| `POST` | `/auth/magic-link` | Request magic link |
| `POST` | `/auth/otp/verify` | Verify OTP |
| `GET` | `/courses` | List all courses |
| `POST` | `/courses` | Create a new course |
| `GET` | `/courses/{id}` | Get course by ID |
| `POST` | `/courses/{id}/scorm` | Upload SCORM package |
| `GET` | `/users` | List users |
| `POST` | `/users/invite` | Invite a new user |
| `GET` | `/users/me` | Get current user profile |

> 📝 Full Swagger/OpenAPI documentation is available at:
> ```
> http://localhost:8000/swagger-ui.html
> ```

---

## 🗄️ Database & Migrations

Elevate uses **Flyway** for database schema migrations. All migrations live in:

```
src/main/resources/db/migration/
```

### Naming Convention
```
V{version}__{description}.sql

Examples:
V1__create_users_table.sql
V2__create_courses_table.sql
V13__fix_scorm_content_column_types.sql
```

### Rules for New Migrations ⚠️
- ✅ Always increment the version number sequentially
- ✅ Never modify an existing migration file
- ✅ Use `IF NOT EXISTS` / `IF EXISTS` guards where appropriate
- ✅ Test your migration on a fresh database before merging
- ❌ Never use `SPRING_JPA_HIBERNATE_DDL_AUTO=create` in production

---

## ⚡ Caching Strategy

Redis is used as a **distributed cache** with the following strategy:

| Cache | TTL | Description |
|-------|-----|-------------|
| User sessions | 30 min | Authenticated user data |
| Course listings | 10 min | Paginated course data |
| SCORM manifest | 60 min | Parsed SCORM package metadata |
| API rate limits | 1 min | Rate limiter counters |

### Cache Configuration
```properties
REDIS_TTL_MINUTES=30   # Default TTL — override per-cache as needed
```

---

## 📧 Email Service

Elevate uses **Mailtrap** for transactional email delivery.

### Email Templates Available
- 📨 User invitation with secure token link
- 🔑 Magic link login email
- 🔢 OTP verification email
- ✅ Account activation confirmation
- 🔔 Course assignment notification

### Local Development
Use **Mailtrap sandbox** to capture emails without actually sending them. Configure in `.env.properties`:
```properties
MAIL_TRAP_HOST=sandbox.smtp.mailtrap.io
MAIL_TRAP_PORT=2525
```

---

## ☁️ File Storage

All media files (thumbnails, SCORM assets, videos) are stored on **Cloudinary**.

### Upload Flow
```
1. Client uploads file to API
2. API streams file to Cloudinary
3. Cloudinary returns secure URL
4. URL stored in database
```

### Supported File Types
- 🖼️ Images: JPG, PNG, WebP (thumbnails)
- 🎬 Videos: MP4, WebM (course videos)
- 📦 Archives: ZIP (SCORM packages)

---

## 🧪 Testing

```bash
# Run all tests
./mvnw test

# Run with coverage report
./mvnw verify

# Run specific test class
./mvnw test -Dtest=CourseServiceTest

# Skip tests (for faster builds)
./mvnw clean package -DskipTests
```

### Test Profiles
- Use `application-test.yml` for test-specific configuration
- Use H2 in-memory database for unit tests
- Use Testcontainers for integration tests against real PostgreSQL/Redis

---

## 📦 Deployment

### Production Docker Build

```bash
# Build production image
docker build -t elevate-app:latest .

# Run with production env file
docker compose --env-file .env.properties up -d
```

### Environment Checklist for Production
- [ ] `SPRING_PROFILES_ACTIVE=prod`
- [ ] `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`
- [ ] `SPRING_JPA_SHOW_SQL=false`
- [ ] Strong JWT secret keys (min 256-bit)
- [ ] Redis password set
- [ ] Cloudinary production keys
- [ ] Stripe live keys
- [ ] Firebase production project

### Dockerfile Overview
```dockerfile
# Stage 1: Build
FROM maven:3.9.6-eclipse-temurin-21 AS builder
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests

# Stage 2: Runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S elevate && adduser -S elevate -G elevate
COPY --from=builder /app/target/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
```

---

## 🤝 Contributing

We love contributions! Here's how to get involved:

### Git Workflow

```bash
# 1. Create a feature branch
git checkout -b feature/your-feature-name

# 2. Make your changes and commit
git commit -m "feat: add SCORM 2004 tracking support"

# 3. Push and open a Pull Request
git push origin feature/your-feature-name
```

### Commit Message Convention

We follow **Conventional Commits**:

```
feat:     New feature
fix:      Bug fix
docs:     Documentation changes
style:    Formatting (no logic change)
refactor: Code restructuring
test:     Adding or updating tests
chore:    Build process, dependencies
```

### Code Review Checklist
- [ ] Does it follow the existing code style?
- [ ] Are there unit tests for new logic?
- [ ] Is a new Flyway migration needed?
- [ ] Are environment variables documented?
- [ ] Has it been tested with Docker?

---

## 🆘 Troubleshooting

| Problem | Solution |
|---------|----------|
| Port already in use | Run `netstat -ano \| findstr :<PORT>` then `taskkill /PID <PID> /F` |
| Variables not set | Run with `--env-file .env.properties` flag |
| Redis auth error | Ensure `REDIS_PASSWORD` is set and non-empty |
| Postgres won't start | Ensure `SPRING_DATABASE_PASSWORD` is non-empty |
| Flyway migration failed | Check migration files are sequential and unmodified |
| Firebase init failed | Verify all `FIREBASE_*` variables are correctly set |
| Bean definition override | Check for duplicate Spring Boot autoconfigure JARs in `pom.xml` |

---

## 📄 License

This project is proprietary software owned by **SCORM/Elevate Team**.
Unauthorized copying, distribution, or modification is strictly prohibited.

---

<div align="center">

Built with ❤️ by the **Elevate Engineering Team**

🎓 *Empowering learning, one course at a time.*

</div>