# CareerFit

CareerFit is a Java/Javalin resume and job matcher with its existing HTML/CSS/JavaScript frontend. The backend persists users, resumes, jobs, and match reports in MySQL using JDBC.

## Requirements

- JDK 17 or newer
- Apache Maven
- MySQL 8.0.16 or newer

## Set up MySQL

Run the schema script once from the `SmartResumeAnalyzer` directory in Command Prompt:

```bat
mysql -u root -p < database\careerfit.sql
```

The script creates an empty `careerfit` database and its four tables. No demo records are inserted.

The backend defaults to `jdbc:mysql://localhost:3306/careerfit?serverTimezone=UTC`, MySQL user `root`, and an empty password. Configure these environment variables when your local MySQL setup differs:

```powershell
$env:CAREERFIT_DB_URL = "jdbc:mysql://localhost:3306/careerfit?serverTimezone=UTC"
$env:CAREERFIT_DB_USER = "root"
$env:CAREERFIT_DB_PASSWORD = "your-local-mysql-password"
```

Credentials are read only by `backend/DatabaseConnection.java`; do not commit real passwords.

## Run locally

From `SmartResumeAnalyzer`, run:

```powershell
mvn -f backend\pom.xml compile exec:java
```

Or run `start-careerfit.bat`. Open `http://127.0.0.1:8080/`. The backend checks the MySQL connection at startup and prints a database error instead of starting in a temporary-storage mode. Set `CAREERFIT_PORT` to use another port.

Register and sign in through the existing pages. Passwords are stored as BCrypt hashes. The browser receives an HttpOnly session cookie; application records are loaded from MySQL and remain available after restarting the Java process. Session cookies expire after 12 hours and must be renewed by signing in.

## Database tables

- `users`: account name, unique email, BCrypt password hash, and account creation time.
- `resumes`: user-owned title, full resume text, extracted skills, and analysis timestamps/count. The full text column preserves the existing edit and analyze workflow.
- `jobs`: user-owned job title, company, description, required skills, and creation time. A job is saved before its comparison is run.
- `match_reports`: user/resume/job references, percentage, missing skills, and comparison time. Each successful comparison is saved automatically.

The tables use foreign keys and user/date indexes. Deleting a user, resume, or job cascades to its dependent data. Skills are stored as MySQL JSON arrays. Reports retain missing skills and derive matched skills from their linked job's required-skill list.

## How the application communicates

The frontend submits JSON requests to the Javalin API using `frontend/js/api.js`. Javalin validates the request, checks the HttpOnly session, and calls the JDBC repository. SQL statements use `PreparedStatement`; user ownership is included in record lookups and updates. MySQL returns generated numeric IDs, represented as strings in JSON for compatibility with the frontend. API responses explicitly select fields and never include password hashes.

For matching, the frontend first saves the job, then requests a comparison using the saved resume and job IDs. The backend compares normalized skill sets, calculates the percentage to two decimal places, persists the report immediately, and returns matched and missing skills. Dashboard and history data are loaded from the authenticated user's database records.

## REST APIs

JSON errors use `{"error":"..."}`. Every endpoint except health, register, and login requires a signed-in user.

| Method | Endpoint | Purpose |
| --- | --- | --- |
| `GET` | `/api/health` | Check that the Java API is running |
| `POST` | `/api/auth/register` | Register a user; returns public account fields only |
| `POST` | `/api/auth/login` | Verify BCrypt password and set the HttpOnly session cookie |
| `GET` | `/api/auth/me` | Return the signed-in user's public profile |
| `PUT` | `/api/auth/me` | Update the signed-in user's name and email |
| `POST` | `/api/auth/password` | Verify the current password and securely replace its BCrypt hash |
| `POST` | `/api/auth/logout` | Expire the session cookie and invalidate the current session |
| `POST` | `/api/resumes` | Save a resume (`title`, `content`) |
| `GET` | `/api/resumes` | List the signed-in user's resumes |
| `GET` | `/api/resumes/{id}` | Retrieve one owned resume |
| `PUT` | `/api/resumes/{id}` | Update an owned resume |
| `DELETE` | `/api/resumes/{id}` | Delete an owned resume and dependent reports |
| `POST` | `/api/resumes/analyze` | Extract recognized skills; updates analysis history for a saved resume |
| `POST` | `/api/jobs` | Save a job (`title`, `description`, optional `companyName` and `requiredSkills`) |
| `GET` | `/api/jobs` | List the signed-in user's saved jobs |
| `GET` | `/api/jobs/{id}` | Retrieve one owned job |
| `POST` | `/api/match` | Compare an owned resume with an owned `jobId`, save the report, and return the result. For compatibility, the previous `jobTitle`, `companyName`, `jobDescription` request form is also accepted and saved as a job. |
| `POST` | `/api/reports` | Compatibility endpoint to retrieve a previously generated report by `id` (`200`); comparison has already persisted it |
| `GET` | `/api/reports` | List the signed-in user's saved reports |
| `GET` | `/api/reports/{id}` | Retrieve one owned report |

## Matching notes

Skill extraction uses the existing built-in vocabulary in `backend/Main.java`. A skill not in that vocabulary is not automatically recognized from text, but users can add resume skills and comma-separated job requirements directly in the existing editor forms. Matching percentage is matched required skills divided by total required skills, rounded to two decimal places. A job with no recognized or explicitly supplied required skills is rejected rather than producing a misleading score.

The profile page loads and updates the signed-in user's name and email. The settings page verifies the current password before changing it; other in-memory sessions for that user are invalidated. Password recovery remains unavailable.
