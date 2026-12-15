# CareerFit project overview

CareerFit is a small Java 17 and MySQL application that compares skills in a user's resume text with skills required by a job description.

## Architecture

```text
HTML/CSS/JavaScript
  -> CareerFitApi (fetch JSON, include HttpOnly cookie)
  -> Javalin routes in backend/Main.java
  -> CareerFitRepository JDBC statements
  -> MySQL careerfit database
```

Javalin also serves the static frontend. `DatabaseConnection` reads JDBC configuration from environment variables. `CareerFitRepository` maps database rows to the existing Java model classes. `ResumeMatcher` computes the overlap of normalized skill sets.

## Application data

- `users`: account profile and BCrypt password hash.
- `resumes`: user-owned title, resume text, extracted skill array, and analysis metadata.
- `jobs`: user-owned title, company, job description, and required-skill array.
- `match_reports`: user/resume/job references, percentage, missing-skill array, and timestamp.

The schema is in `database/careerfit.sql`. Foreign keys cascade when an owning record is deleted; composite report foreign keys ensure a report cannot link another user's resume or job.

## Current boundaries

Skill extraction uses a fixed vocabulary defined in `Main`; unrecognized skills are not extracted automatically. Users can also add comma-separated resume skills and explicit job requirements in the existing editor forms. The password-recovery link is informational only and password recovery is not implemented.

## Run and API details

Follow `README.md` for MySQL setup, environment variables, build/start commands, and the complete route list. The backend requires a configured MySQL account at startup; it does not switch to demo or in-memory persistence when the database is unavailable.
