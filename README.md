# 🧠 AI-Driven Personal Knowledge Base

A Spring Boot REST API that helps you store, organize, and rediscover personal notes using **AI-powered semantic search**, **auto-linking**, and **daily summarisation workflows**.

<img width="1460" height="850" alt="image" src="https://github.com/user-attachments/assets/fc6377dd-c47f-4b3c-9e52-ef43271de04d" />

---

## ✨ Features

| Feature | Details |
|---|---|
| 🔐 JWT Authentication | Stateless auth – register, login, protected routes |
| 📝 Note CRUD | Create, read, update, delete with pagination |
| 🏷️ Tag System | Organise notes with user-scoped tags |
| 🔍 Keyword Search | Full-text search across title + content |
| 🤖 Semantic Search | Find notes *by meaning* using OpenAI embeddings |
| 🔗 Auto-Linking | Daily job connects related notes by vector similarity |
| ✍️ AI Summarisation | Long notes auto-summarized by GPT |
| ❓ AI Q&A | Ask questions answered from your own notes |
| ⏰ Daily Workflows | Spring `@Scheduled` jobs run every night |
| 📊 Stats Endpoint | Overview of your knowledge base health |
| 📖 Swagger UI | Interactive API docs at `/swagger-ui.html` |
| 🐳 Docker Ready | One-command Docker Compose setup |

---

## 🚀 Quick Start (Local Dev – No Docker)

> Uses **H2 in-memory database** and **mock AI** (no API key needed).

### Prerequisites
- Java 25
- Maven 3.15

### Steps

```bash
# 1. Clone the repo
git clone https://github.com/w-dante/ai-knowledge-base.git
cd ai-knowledge-base

# 2. Run the app (H2 DB, mock embeddings)
./mvnw spring-boot:run

# 3. Open Swagger UI
open http://localhost:8080/swagger-ui.html
```

A **demo account** is seeded automatically:
- Username: `demo`
- Password: `password123`

---

## 🐳 Quick Start (Docker Compose – Full Stack)

Starts the app **and PostgreSQL with pgvector**.

```bash
# 1. Copy and fill in secrets
cp .env.example .env
# Edit .env with your OPENAI_API_KEY and JWT_SECRET

# 2. Start everything
docker-compose up -d

# 3. Check health
curl http://localhost:8080/actuator/health
```

---

## 🔑 Environment Variables

| Variable | Required | Default | Description |
|---|---|---|---|
| `OPENAI_API_KEY` | No* | `sk-placeholder` | OpenAI key for real embeddings & summaries |
| `JWT_SECRET` | Yes (prod) | `your-super-secret...` | JWT signing key (≥32 chars) |
| `DB_USERNAME` | Docker only | — | PostgreSQL username |
| `DB_PASSWORD` | Docker only | — | PostgreSQL password |

> *Without `OPENAI_API_KEY` the app runs in **mock mode**: random embeddings, stub summaries. All other features work normally.

---

## 📡 API Reference

### Authentication

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/auth/register` | Create account, receive JWT |
| `POST` | `/api/auth/login` | Login, receive JWT |

All subsequent requests need the header:
```
Authorization: Bearer <your-jwt-token>
```

---

### Notes

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/notes` | Create a note |
| `GET` | `/api/notes` | List notes (paginated) |
| `GET` | `/api/notes/{id}` | Get note + linked notes |
| `PUT` | `/api/notes/{id}` | Update note |
| `DELETE` | `/api/notes/{id}` | Delete note |
| `GET` | `/api/notes/search?q=keyword` | Keyword search |
| `POST` | `/api/notes/search/semantic` | Semantic/AI search |
| `POST` | `/api/notes/ask` | Ask AI a question from your notes |
| `GET` | `/api/notes/stats` | Knowledge base statistics |

---

### Tags

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/tags` | List all tags |
| `POST` | `/api/tags` | Create a tag |
| `DELETE` | `/api/tags/{id}` | Delete a tag |

---

## 📋 Example Requests

### Register
```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"alice","email":"alice@example.com","password":"securepass"}'
```

### Create a Note
```bash
curl -X POST http://localhost:8080/api/notes \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{"title":"My First Note","content":"Notes on Spring Boot...","tags":["java","backend"]}'
```

### Semantic Search
```bash
curl -X POST http://localhost:8080/api/notes/search/semantic \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{"query":"how do vector embeddings work?","topK":5}'
```

### Ask AI
```bash
curl -X POST http://localhost:8080/api/notes/ask \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{"question":"What have I written about machine learning?"}'
```

---

## ⏰ Daily Scheduled Workflows

Three automated jobs keep your knowledge base fresh:

| Time | Job | What it does |
|---|---|---|
| **01:00 AM** | Embedding Generation | Generates OpenAI embeddings for notes missing them |
| **01:30 AM** | Note Summarisation | AI-summarises notes >200 characters |
| **02:00 AM** | Auto-Link Builder | Links semantically similar notes (≥80% cosine similarity) |
| **Every hour** | Heartbeat | Logs that the service is running |

These run automatically via Spring's `@Scheduled` and generate daily GitHub-visible commits when combined with a nightly push workflow.

---

## 🏗️ Project Structure

```
src/main/java/com/knowledgebase/
├── KnowledgeBaseApplication.java    # Entry point
├── config/
│   ├── SecurityConfig.java          # Spring Security + JWT filter setup
│   ├── OpenApiConfig.java           # Swagger/OpenAPI configuration
│   ├── GlobalExceptionHandler.java  # Centralised error handling
│   └── DataInitializer.java         # Dev seed data
├── controller/
│   ├── AuthController.java          # POST /api/auth/**
│   ├── NoteController.java          # CRUD + search + AI endpoints
│   └── TagController.java           # Tag management
├── dto/
│   └── Dtos.java                    # All request/response DTOs
├── entity/
│   ├── User.java                    # User account
│   ├── Note.java                    # Note with embedding + links
│   └── Tag.java                     # User-scoped label
├── repository/
│   ├── UserRepository.java
│   ├── NoteRepository.java
│   └── TagRepository.java
├── scheduler/
│   └── DailyKnowledgeWorkflow.java  # @Scheduled daily jobs
├── security/
│   ├── JwtUtils.java                # Token generation + validation
│   └── JwtAuthenticationFilter.java # Request filter
└── service/
    ├── AuthService.java             # Register + login logic
    ├── NoteService.java             # Core business logic + AI calls
    ├── TagService.java              # Tag CRUD
    ├── OpenAiService.java           # OpenAI API wrapper (with mock mode)
    └── UserDetailsServiceImpl.java  # Spring Security user loading
```

---

## 🔒 Security

- **Passwords** hashed with BCrypt
- **JWT** tokens (24h expiry, HS256-signed)
- **Stateless** sessions – no server-side session storage
- **Per-user data isolation** – all queries scoped to the authenticated user
- **Input validation** via `@Valid` + Bean Validation annotations
- **Global exception handler** – never leaks stack traces
- **Non-root Docker user** in production container

---

## 🧪 Running Tests

```bash
./mvnw test
```

Tests include:
- `NoteServiceUtilsTest` – unit tests for embedding math (cosine similarity, serialization)
- `AuthIntegrationTest` – full Spring context integration test for register/login flow

---

## 🛠️ Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 4.0.3 |
| Security | Spring Security + JWT (jjwt 0.12) |
| Database (dev) | H2 in-memory |
| Database (prod) | PostgreSQL 16 + pgvector |
| AI | OpenAI API (embeddings + GPT) |
| HTTP Client | Spring WebFlux WebClient |
| Docs | SpringDoc OpenAPI 3 (Swagger UI) |
| Build | Maven |
| Container | Docker + Docker Compose |

---

## 📈 Resume Pitch

> *"Built an AI-powered knowledge management REST API with Spring Boot, featuring semantic search via OpenAI embeddings, automated daily note summarization and auto-linking workflows using Spring Scheduler, and JWT-secured endpoints with full Swagger documentation."*
