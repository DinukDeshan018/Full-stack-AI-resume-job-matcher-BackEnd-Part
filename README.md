# ResumeMatch — AI-Powered Resume / Job Matcher

Full-stack MVP: Spring Boot (Java 17) backend + Angular 17 frontend + MySQL.
Register/Login (JWT), upload a PDF resume, paste a job description, get a
match score, missing keywords, and improvement suggestions. Includes a
simple Admin dashboard.

No AI API key is required to run this. Analysis runs in **mock mode**
(keyword-overlap scoring) out of the box, and is built so a real
Anthropic/OpenAI key can be plugged in later without touching the rest
of the code.

---

## 1. Prerequisites

- Java 17+ (`java -version`)
- Maven 3.9+ (`mvn -version`)
- Node.js 18+ and npm (`node -v`)
- Angular CLI: `npm install -g @angular/cli`
- MySQL 8 running locally

## 2. Backend setup (Spring Boot)

1. Create the database (or let Hibernate auto-create it — see `application.properties`,
   `createDatabaseIfNotExist=true` is already set):
   ```sql
   CREATE DATABASE resume_matcher_db;
   ```

2. Open `backend/src/main/resources/application.properties` and set your real
   MySQL password:
   ```properties
   spring.datasource.password=YOUR_MYSQL_PASSWORD
   ```

3. Run it:
   ```bash
   cd backend
   mvn spring-boot:run
   ```
   Backend starts on **http://localhost:8080**

   > The **first user who registers automatically becomes ADMIN**. Register
   > yourself first via `/register` in the app to get access to `/admin`.

## 3. Frontend setup (Angular)

```bash
cd frontend
npm install
ng serve
```
Frontend starts on **http://localhost:4200**

The app is pre-configured to call the backend at `http://localhost:8080`
(see `src/app/services/*.ts` — change `API_URL` there if you deploy
elsewhere).

## 4. Using the app

1. Go to http://localhost:4200/register and create an account (this first
   account is ADMIN).
2. Log in → Upload a PDF resume → paste a job description → Analyze.
3. See your match score, missing keywords, and suggestions.
4. Check `/history` for past analyses, `/admin` for the admin dashboard
   (only visible/accessible to ADMIN).

## 5. Switching from mock AI to a real AI provider

Right now `MockAiAnalysisServiceImpl` does keyword-overlap scoring — no
external calls, so it works with zero setup. When you get a real
Anthropic or OpenAI key:

1. Create a new class, e.g. `AnthropicAiAnalysisServiceImpl`, implementing
   `AiAnalysisService` (see `service/AiAnalysisService.java`) that calls the
   real API and parses a JSON response into `AiAnalysisResult`.
2. Annotate `MockAiAnalysisServiceImpl` with
   `@ConditionalOnProperty(name = "app.ai.provider", havingValue = "mock", matchIfMissing = true)`
   and your new class with `havingValue = "anthropic"`.
3. Flip `app.ai.provider=anthropic` in `application.properties` and put your
   key in `app.ai.api-key`.
4. No controller/service code elsewhere needs to change — that's the point
   of coding against the `AiAnalysisService` interface.

## 6a. Running with Docker (recommended for quick demos)

No local Java/Node/MySQL installs needed - just Docker.

```bash
cp .env.example .env
# edit .env if you want a real AI provider, otherwise the defaults (mock mode) work as-is
docker compose up --build
```

- Frontend: http://localhost:4200
- Backend: http://localhost:8080
- MySQL data persists in a named Docker volume between restarts

Stop everything with `docker compose down` (add `-v` to also wipe the database volume).

## 6b. Running the tests

```bash
cd backend
mvn test
```

Covers:
- `MockAiAnalysisServiceImplTest` - keyword-overlap scoring logic (full match, no match,
  partial match, neutral score, score clamping)
- `AuthServiceTest` - registration (including "first user becomes ADMIN"), duplicate email
  handling, and login token generation, using Mockito to isolate the service from the
  database and Spring Security

## 6c. PDF export

Every analysis result can be downloaded as a one-page PDF report (match score, missing
keywords, suggestions) - click **"Download PDF report"** on the results page. Generated
server-side with Apache PDFBox (`PdfReportService`), the same library already used for
reading uploaded resumes, so no new dependency was needed.

Endpoint: `GET /api/resume/{analysisId}/export-pdf` (JWT-protected, ownership-checked).

## 7. Project structure

```
backend/
  src/main/java/com/resumematcher/
    entity/        User, Resume, JobAnalysis, Role
    repository/     Spring Data JPA repositories
    dto/            Request/response objects
    security/       JWT util, filter, UserDetailsService
    config/         Spring Security config (CORS, routes, JWT filter chain)
    service/        Business logic (Auth, Resume, PDF extraction, AI interface + mock impl)
    controller/      AuthController, ResumeController, AdminController
    exception/       Centralized error handling
frontend/
  src/app/
    pages/          register, login, upload, results, history, admin, navbar
    services/       auth, resume, admin (HttpClient wrappers)
    guards/         auth.guard, admin.guard
    interceptors/   jwt.interceptor (attaches Bearer token to every request)
```

## 8. Talking points for interviews

- JWT-based stateless auth with Spring Security (`SecurityFilterChain`, custom
  `OncePerRequestFilter`)
- Role-based access control (`USER` vs `ADMIN`, `hasRole("ADMIN")` on `/api/admin/**`)
- PDF text extraction with Apache PDFBox
- Clean separation via an `AiAnalysisService` interface — swappable AI backend
  without touching controllers (Strategy pattern)
- Global exception handling with `@RestControllerAdvice`
- Angular reactive forms, route guards, HTTP interceptors, and SVG data
  visualization (the match-score gauge on the results page)
