# CareerFit

CareerFit keeps its existing HTML/CSS/JavaScript frontend and serves it from a small Javalin API. The backend uses Core Java and Maven; account and application data stay temporarily in server memory and are cleared when the process stops. There is no MySQL or JDBC implementation in this phase.

## Run locally

1. Install JDK 17 or newer and Apache Maven.
2. From the `SmartResumeAnalyzer` directory, run `start-careerfit.bat`, or run `mvn -f backend/pom.xml compile exec:java`.
3. Open `http://127.0.0.1:8080/`.
4. Register, then sign in. The backend sets an HttpOnly cookie; the frontend does not keep credentials or a fake browser session.
5. Account records, resumes, jobs, reports, and server sessions are temporary and are cleared when the Java process restarts.

Set `CAREERFIT_PORT` to choose another listening port.

## REST endpoints

Data endpoints require a signed-in user except registration and login. Request and response bodies use JSON; errors have the form `{"error":"..."}`.

| Method | Endpoint | Success | Purpose |
| --- | --- | --- | --- |
| `POST` | `/api/auth/register` | `201` | Create an account with name, email, password |
| `POST` | `/api/auth/login` | `200` | Verify credentials and set an HttpOnly cookie |
| `GET` | `/api/auth/me` | `200` | Return the signed-in user |
| `POST` | `/api/auth/logout` | `204` | End the in-memory session |
| `POST` | `/api/resumes` | `201` | Save a resume (`title`, `content`) |
| `GET` | `/api/resumes` | `200` | List the signed-in user's resumes |
| `GET` | `/api/resumes/{id}` | `200` | Read a resume |
| `PUT` | `/api/resumes/{id}` | `200` | Update a resume |
| `DELETE` | `/api/resumes/{id}` | `204` | Delete a resume |
| `POST` | `/api/resumes/analyze` | `200` | Extract recognized skills (`content`, optional `id`, `title`) |
| `POST` | `/api/jobs` | `201` | Save a job (`title`, `description`, optional `requiredSkills`) |
| `GET` | `/api/jobs` | `200` | List the signed-in user's jobs |
| `GET` | `/api/jobs/{id}` | `200` | Read a job |
| `POST` | `/api/match` | `200` | Compare `resumeId` with `jobTitle`, `jobDescription`, and optional `companyName` |
| `POST` | `/api/reports` | `201` | Save a comparison report by `id` for history |
| `GET` | `/api/reports` | `200` | List saved reports |
| `GET` | `/api/reports/{id}` | `200` | Read a saved report |

`GET /api/health` is also available without authentication. The report-save and resume-analysis routes are retained to support the existing dashboard workflow.

## Backend and persistence status

The backend is intentionally kept in `backend/Main.java` plus the `User`, `Resume`, `Job`, `MatchReport`, and `ResumeMatcher` model/matching files. `ResumeMatcher` retains the existing skill-set comparison algorithm. Skill extraction recognizes the existing built-in vocabulary; skills outside it are not included.

Registration, login, resumes, jobs, reports, and sessions use temporary server memory. They are lost when the process restarts and are not database-backed. `database/careerfit.sql` is intentionally empty; no schema or database operations are part of this phase.
