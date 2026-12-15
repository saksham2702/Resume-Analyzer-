# CareerFit final audit and test report

**Audit date:** 15 December 2026  
**Project:** `SmartResumeAnalyzer`  
**Overall result:** **PARTIAL — source builds and focused checks pass; live MySQL/API acceptance testing is blocked by database credentials. Do not present this as end-to-end verified yet.**

## A. Project status

The project has an HTML/CSS/JavaScript frontend, Java 17/Javalin backend, JDBC repository, BCrypt authentication, and a four-table MySQL schema. A JDK 17/Maven build completed successfully. Focused Java tests confirmed the matcher result and BCrypt behavior; frontend syntax, local links, and API-service payload checks passed.

The machine's MySQL service is running, but no CareerFit database credentials are configured. A connection attempt as `root` with an empty password was rejected (`MySQL Error 1045`). The SQL script was therefore **not applied**, and the Java server could not be run through to its API routes. Registration/login persistence, endpoint status behavior against Javalin, database CRUD, two-user isolation, refresh/re-login persistence, and browser behavior remain unverified. The Maven test lifecycle succeeds but the repository currently contains no committed automated test classes.

The project is suitable for continued evaluation after configuring a MySQL account and running the acceptance flow below; it is not yet a verified live deployment.

## B. Feature verification

“Partial” means source/UI wiring exists but the requested end-to-end behavior could not be demonstrated with the unavailable database connection, or the feature has a known limitation.

| Feature | Result | Evidence / limitation |
|---|---|---|
| Home page | PASS | `frontend/index.html` contains the home page and navigation. |
| About page | PASS | About section is present on the home page. |
| FAQ page | PASS | FAQ section is present; its descriptions were corrected to match the actual implementation. |
| Registration | PARTIAL | `/api/auth/register` stores a BCrypt hash and maps duplicate-email SQL errors to 409; no live database registration was possible. |
| Login | PARTIAL | `/api/auth/login` verifies BCrypt and sets an HttpOnly cookie; not tested against a stored MySQL account. |
| Dashboard | PARTIAL | `CareerFitService.getDashboard()` loads user, resumes, and reports from APIs; no fake dashboard records are used. Live rendering/data load was not exercised. |
| Resume management | PARTIAL | Resume create/list/read/update/delete and analysis routes use JDBC. The UI now accepts manually supplied comma-separated skills as well as extracting recognized text skills. Database CRUD was not exercised. |
| Job management | PARTIAL | Job create/list/read endpoints and explicit skills are implemented; the matcher UI saves jobs before comparison. There is no separate job-list/edit/delete screen. Database CRUD was not exercised. |
| Skill matching | PARTIAL | `ResumeMatcher` compares normalized skill sets. A real Java smoke test passed; the API-to-database flow was not run. |
| Match percentage | PARTIAL | The smoke test verified 2 of 3 requirements gives 66.67%; full API response unverified. |
| Missing skills | PARTIAL | The smoke test verified SQL is reported missing when only Java/MySQL are in the resume; full API response unverified. |
| Match reports | PARTIAL | `/api/match` persists reports; report APIs read by owner. No MySQL insert/read was possible. Reports are saved automatically when comparison succeeds. |
| User isolation | PARTIAL | Owner IDs are included in repository reads/updates/deletes; composite report foreign keys require matching owners. Two-account live isolation test was blocked. |
| Profile editing | PARTIAL | Profile load/update endpoints and frontend form are implemented, but not live-tested. |
| Password change | PARTIAL | Current password is checked with BCrypt, the new password is hashed, and other in-memory sessions are revoked. Not live-tested. |
| Password recovery | FAIL / not implemented | “Forgot password?” displays that recovery is unavailable; there is no recovery API. |

### Hardcoded data review

- `careerfit.sql` contains no `INSERT` seed records.
- Dashboard counts/activity are derived from API responses; placeholders shown while loading are not sample data.
- The recognized skill vocabulary is a fixed list in `Main`; this is an intentional boundary, not sample account data.
- There is no separate saved-jobs list UI, despite the authenticated list endpoint.

## C. Java syllabus coverage

References below are to the Java source under `SmartResumeAnalyzer/backend`. “Not used” means the project does not intentionally demonstrate that syllabus topic; it should be prepared separately for the viva rather than added artificially.

### Object-oriented programming

| Concept | Status | Actual location / usage |
|---|---|---|
| Classes and objects | USED | `Main`, `CareerFitRepository`, `DatabaseConnection`, `User`, `Resume`, `Job`, `MatchReport`, `ResumeMatcher`; objects are created in routes/repository mapping. |
| Methods | USED | Route handlers and methods such as `CareerFitRepository.saveResume`, `Main.compare`, and `ResumeMatcher.compare`. |
| Constructors | USED | Model constructors validate and initialize fields; repository record `UserCredentials` has a Java record constructor. |
| `this` and `static` | USED | Model constructors/accessors use `this`; utility methods and shared configuration in `Main`/`DatabaseConnection` are static. |
| Inheritance | USED | `Main.ApiError extends RuntimeException`. No model inheritance hierarchy is used. |
| Polymorphism | USED (library callbacks) | Javalin routes receive lambdas/method references implementing handler interfaces. There is no project-defined method-overriding hierarchy. |
| Abstraction | USED | `CareerFitRepository` hides SQL details from route code; JDBC `Connection`, `PreparedStatement`, and `ResultSet` are abstractions. |
| Interfaces | USED | JDBC interface types in `CareerFitRepository` and Javalin handler interfaces used by route lambdas. |
| Encapsulation | USED | Model/repository fields are private; models expose validated methods and defensive copies for skill sets. |

### Java fundamentals

| Concept | Status | Actual location / usage |
|---|---|---|
| Multidimensional arrays | NOT USED | `Main` uses a one-dimensional `String[] SKILLS`, not a matrix. |
| String immutability | NOT USED as a demonstrated topic | The code uses Java `String`, but does not demonstrate immutability as a feature. |
| String pool | NOT USED as a demonstrated topic | String literals exist, but the project does not intentionally demonstrate pooling. |
| String comparison/manipulation | USED | `User`, `Main`, and `CareerFitRepository`: `trim`, case normalization, validation, `equals`, `equalsIgnoreCase`, and path/payload handling. |
| `StringBuilder` / `StringBuffer` | NOT USED | No occurrences in backend source. |
| Wrapper classes | USED | `Integer.parseInt`/`Long.parseLong` for configuration/IDs and `Double.isNaN` for percentage validation. |

### Exception handling

| Concept | Status | Actual location / usage |
|---|---|---|
| Checked exceptions | USED | `SQLException` in repository methods; `IOException` while finding frontend files; methods declare exceptions. |
| Unchecked exceptions | USED | `Main.ApiError` extends `RuntimeException`; validation uses `IllegalArgumentException`. |
| `try` / `catch` | USED | JDBC try-with-resources in `CareerFitRepository`; catches in registration, JSON parsing, origin validation, and error mapping. |
| `finally` | NOT USED explicitly | Resource cleanup uses try-with-resources; there is no `finally` clause. |
| Multiple `catch` clauses on one `try` | NOT USED | There are separate catches in different methods, but not a single try followed by multiple catch clauses. |
| Multi-catch (`catch (A | B)`) | NOT USED | No multi-catch syntax. |

### Collections framework

| Concept | Status | Actual location / usage |
|---|---|---|
| `ArrayList` | USED | API result lists in `Main`; list reads in `CareerFitRepository`. |
| `LinkedList` | NOT USED | — |
| `HashSet` | USED | Resume/job skills and matched/missing skill sets. |
| `LinkedHashSet` | NOT USED | — |
| `TreeSet` | NOT USED | — |
| `HashMap` | NOT USED | No `HashMap` instantiation; `ConcurrentHashMap` is used for sessions. |
| `LinkedHashMap` | USED | Ordered API response maps and display-skill mappings in `Main`. |
| `TreeMap` | NOT USED | — |
| `Queue` | NOT USED | — |
| `Deque` | NOT USED | — |
| `PriorityQueue` | NOT USED | — |
| `Iterator` / `ListIterator` | NOT USED explicitly | Collections are processed with enhanced `for` loops. |
| `Comparable` | NOT USED explicitly | No project model implements `Comparable`. |
| `Comparator` | USED | `String.CASE_INSENSITIVE_ORDER` is passed to list sorting in `Main`. |
| `Collections` utilities | USED | `Collections.unmodifiableMap` protects the skill-pattern map in `Main`. |

## D. Database audit

| Check | Result | Evidence / limitation |
|---|---|---|
| Database creation | SOURCE VERIFIED; NOT EXECUTED | `careerfit.sql` creates and selects `careerfit`; credentials prevented applying it. |
| Four-table design | SOURCE VERIFIED | `users`, `resumes`, `jobs`, `match_reports`; no seed inserts. |
| Primary/unique keys | SOURCE VERIFIED | Auto-increment primary keys; unique user email; composite owner/resource unique keys for report links. |
| Foreign keys | SOURCE VERIFIED | Resume/job → user; report → user and composite `(user_id, resume_id)` / `(user_id, job_id)`. |
| Indexes | SOURCE VERIFIED | Owner/date indexes and report lookup indexes. |
| Types/checks | SOURCE VERIFIED | InnoDB, utf8mb4, JSON skill arrays, DECIMAL percentage, and 0–100 check constraint. |
| Referential integrity | NOT EXECUTED | Composite keys are present in SQL, but constraints were not created or exercised in MySQL. |
| JDBC connection | BLOCKED | No `CAREERFIT_DB_*` variables were set; local root with blank password was rejected (1045). |
| Prepared statements | SOURCE VERIFIED | Repository SQL uses `PreparedStatement` and parameter binding for values. |
| Try-with-resources | SOURCE VERIFIED | Connections, statements, and result sets are closed in repository operations. |
| SQL exception handling | SOURCE VERIFIED | Duplicate key state maps to HTTP 409; other SQL failures reach the server error handler and are logged. |
| Password hashing | UNIT SMOKE TEST PASS | BCrypt accepted the correct password and rejected a wrong password in an isolated Java smoke test; no user was inserted. |
| Owner access restrictions | SOURCE VERIFIED | Queries predicate on user ID; composite FKs prevent cross-owner report links. Runtime access-control test not performed. |
| CRUD coverage | PARTIAL | Resumes have create/read/update/delete; users have create/read/profile-update/password-update but no account-delete route; jobs have create/read but no update/delete; reports have create/read and cascade deletion. |

`resumes.resume_content`, `analysis_count`, and `analyzed_at` preserve the existing editor/analyzer workflow. `jobs.company_name` matches the existing comparison form. These are compatibility fields in the requested four-table design, not extra tables.

## E. API and frontend/backend testing

### Endpoint inventory

The route/method/body/status behavior below was inspected in `backend/Main.java`. “Not runtime-tested” applies to every route because the application could not reach MySQL.

| Method and URL | Request / success response | Main status behavior | Runtime test |
|---|---|---|---|
| `GET /api/health` | No body → `{"status":"ok"}` | 200 | Not runtime-tested |
| `POST /api/auth/register` | `{name,email,password}` → `{user:{id,name,email}}` | 201; 400 invalid fields; 409 duplicate email | Not runtime-tested |
| `POST /api/auth/login` | `{email,password}` → `{user}` plus HttpOnly cookie | 200; 401 invalid credentials | Not runtime-tested |
| `GET /api/auth/me` | Cookie → `{user}` | 200; 401 unsigned | Not runtime-tested |
| `PUT /api/auth/me` | `{name,email}` → `{user}` | 200; 400 invalid; 409 duplicate email | Not runtime-tested |
| `POST /api/auth/password` | `{currentPassword,newPassword}` | 204; 400 invalid length; 401 wrong current password | Not runtime-tested |
| `POST /api/auth/logout` | Cookie → empty response | 204 | Not runtime-tested |
| `POST /api/resumes` | `{title,content,skills?}` → `{resume}` | 201; 400 invalid/oversize | Not runtime-tested |
| `GET /api/resumes` | Cookie → `{resumes:[...]}` | 200 | Not runtime-tested |
| `GET /api/resumes/{id}` | Cookie and owned ID → `{resume}` | 200; 404 not found/not owned | Not runtime-tested |
| `PUT /api/resumes/{id}` | `{title,content,skills?}` → `{resume}` | 200; 400 invalid; 404 not owned | Not runtime-tested |
| `DELETE /api/resumes/{id}` | Cookie and owned ID | 204; 404 not owned | Not runtime-tested |
| `POST /api/resumes/analyze` | `{content,id?,title?}` → `{extractedSkills}` | 200; 400 invalid; 404 missing resume; 409 unsaved edits | Not runtime-tested |
| `POST /api/jobs` | `{title,description,companyName?,requiredSkills?}` → `{job}` | 201; 400 invalid; 422 no usable requirements | Not runtime-tested |
| `GET /api/jobs` | Cookie → `{jobs:[...]}` | 200 | Not runtime-tested |
| `GET /api/jobs/{id}` | Cookie and owned ID → `{job}` | 200; 404 not found/not owned | Not runtime-tested |
| `POST /api/match` | `{resumeId,jobId}` → report; legacy job-detail request also accepted | 200; 400 invalid; 404 non-owned IDs; 422 no recognized skills | Not runtime-tested |
| `POST /api/reports` | `{id}` → `{report}` for compatibility; match has already saved it | 200; 404 not found/not owned | Not runtime-tested |
| `GET /api/reports` | Cookie → `{reports:[...]}` | 200 | Not runtime-tested |
| `GET /api/reports/{id}` | Cookie and owned ID → `{report}` | 200; 404 not found/not owned | Not runtime-tested |

API errors use `{"error":"..."}`. SQL/runtime failures are handled by the global Javalin exception handler. Response maps select public fields; password hashes are not returned.

### Checks actually executed

| Check | Result |
|---|---|
| Maven Java 17 `compile` | PASS — 8 Java source files compiled. |
| Maven `test` lifecycle | PASS — build succeeded; there are no committed test classes. |
| Focused Java smoke test | PASS — actual `ResumeMatcher` returned 66.67%, matched `{java,mysql}`, missing `{sql}`; actual BCrypt accepted the correct password and rejected a wrong one. Temporary harness was outside the project. |
| Frontend JavaScript syntax (`node --check`) | PASS — API, auth, service, and dashboard scripts. |
| Frontend service contract smoke test | PASS — job saved before comparison; manual resume/job skill payloads sent; profile/password request shapes checked with a stub API. This is not a live API test. |
| Local HTML asset/link references | PASS — all checked local `href`/`src` paths resolve. |
| POM XML and IDE diagnostics | PASS — valid XML; Problems panel reported no remaining errors. |
| `git diff --check` | PASS. |
| MySQL connection/schema import | BLOCKED — root authentication rejected; no credentials configured. |
| Javalin HTTP/browser and end-to-end MySQL flow | BLOCKED — application startup requires the unavailable MySQL connection. |

### Requested acceptance scenarios

| Scenario | Result |
|---|---|
| Register new account / duplicate email | NOT RUN — DB authentication unavailable |
| Valid / invalid login | NOT RUN — DB authentication unavailable |
| Save resume / skills | PARTIAL — frontend request payload and Java compilation checked; no database write |
| Save job / required skills | PARTIAL — frontend request payload and Java compilation checked; no database write |
| Generate match | PARTIAL — matcher unit smoke test passed; API request not run |
| Verify percentage / missing skills | PARTIAL — independently checked 2/3 = 66.67%, missing SQL in Java smoke test |
| Persist and retrieve report | NOT RUN — no database connection |
| Refresh dashboard / logout / re-login persistence | NOT RUN — no server session/API run |
| Two-user data isolation | NOT RUN — owner predicates/composite foreign keys reviewed only |
| Empty/invalid API inputs | NOT RUN over HTTP — validation branches reviewed in source |

## F. Bugs and gaps addressed during this audit

1. **Visible profile and password forms were placeholders.** Added JDBC-backed `PUT /api/auth/me` and `POST /api/auth/password`, populated the profile form from the API, enabled profile updates, and invalidated other in-memory sessions after password changes.
2. **The database could accept a report that linked another user's resume or job if inserted outside the application.** Added owner/resource composite unique indexes and composite report foreign keys.
3. **Manual skill entry was missing from the frontend.** Added comma-separated resume skills and required job skills in existing forms and passed them to the existing APIs; recognized resume-text skills are retained.
4. **Report persistence timing was misleading.** Reports are written by `/api/match`; the results UI now says “Report Saved” and does not present a redundant save action. The legacy `POST /api/reports` endpoint remains a compatibility retrieval route and returns 200.
5. **Public information pages had outdated or uncertain feature descriptions.** Updated FAQ/feature copy to describe the actual vocabulary-based analysis and matching behavior.
6. **Static-analysis warnings appeared on model constructor dispatch, an unused import, and the startup connection variable.** Model classes are final, the unused import was removed, and startup now validates the connection.
7. **The project overview file was empty.** Added architecture, schema, and feature-boundary notes.

All changes compile and pass the checks listed above. Fixes that require MySQL cannot be confirmed until the acceptance tests are run with valid credentials.

## G. Remaining issues and constraints

- MySQL root credentials were not supplied/configured. The service is running, but blank-password access fails. The schema was not imported.
- No complete UI/API/MySQL scenario, duplicate-email DB test, endpoint status test, cross-account test, or persistence-after-restart test has been executed.
- The app has no committed automated Java tests; `mvn test` currently validates the build only. The focused matcher/BCrypt harness was temporary.
- Password recovery is not implemented.
- The UI does not provide a separate saved-jobs list or job edit/delete actions, although jobs can be saved during matching and listed by API.
- Skill recognition from free text is limited to the vocabulary in `Main`; explicit manual skills cover terms outside that vocabulary.
- Session tokens are held in process memory and must be renewed after restarting the Java server; account/application data is in MySQL.
- MySQL JSON and enforced `CHECK` constraints require a compatible MySQL version (README specifies 8.0.16+).

## H. Run instructions

1. Install JDK 17+ and Maven. Start the MySQL 8.0.16+ Windows service (`MySQL80`) from Services or an elevated PowerShell:

   ```powershell
   Start-Service MySQL80
   ```

2. Import the empty schema from **Command Prompt** in `SmartResumeAnalyzer` using an administrator database account:

   ```bat
   mysql -u root -p < database\careerfit.sql
   ```

3. Prefer a dedicated application account. In MySQL Workbench or an authenticated MySQL prompt, create/grant one (replace the sample password locally; do not commit it):

   ```sql
   CREATE USER 'careerfit_app'@'localhost' IDENTIFIED BY 'replace-with-a-local-secret';
   GRANT SELECT, INSERT, UPDATE, DELETE ON careerfit.* TO 'careerfit_app'@'localhost';
   ```

4. In the PowerShell window that will run the backend, set:

   ```powershell
   $env:CAREERFIT_DB_URL = "jdbc:mysql://localhost:3306/careerfit?serverTimezone=UTC"
   $env:CAREERFIT_DB_USER = "careerfit_app"
   $env:CAREERFIT_DB_PASSWORD = "replace-with-a-local-secret"
   ```

5. From `SmartResumeAnalyzer`, build and start the backend (which also serves the frontend):

   ```powershell
   mvn -f backend\pom.xml test
   mvn -f backend\pom.xml compile exec:java
   ```

   Startup checks JDBC and fails explicitly if the database is unavailable. The default URL is `http://127.0.0.1:8080/`; override with `CAREERFIT_PORT` if needed.

6. Open the URL, register two distinct accounts, and test the full sequence: save a resume with skills; save/compare a job with explicit required skills; verify the score and missing skills; confirm the report appears in history; refresh and sign out/in; verify persistence; sign in as the second user and confirm the first user's IDs return not found.

## I. Viva preparation

### Architecture explanation

The browser loads the existing static HTML/CSS/JavaScript from Javalin. `CareerFitApi` sends JSON with browser credentials; the server checks the HttpOnly session cookie, validates input, and calls `CareerFitRepository`. The repository uses JDBC `PreparedStatement`s and try-with-resources to operate on MySQL. Java model classes hold validated data, and `ResumeMatcher` calculates overlap. User-owned data is fetched with the authenticated user's database ID.

### Database explanation

`users` is the parent account table. `resumes` and `jobs` each belong to a user. `match_reports` points to the owner, resume, and job and stores the percentage and missing skills. Composite report foreign keys ensure those linked resources share the same owner. `ON DELETE CASCADE` removes dependent records. Passwords contain BCrypt hashes, not plaintext.

### API explanation

Auth routes register/login and set/clear an HttpOnly cookie. Resume/job routes save and retrieve records. The browser saves a job, then posts its ID and a resume ID to `/api/match`. The backend compares skill sets and saves the report; report-list/detail routes read history. Error responses include a message and appropriate HTTP status.

### Java concepts demonstrated

Classes, objects, constructors, encapsulation, static methods, inheritance (`ApiError`), callback/interface-based polymorphism, JDBC interfaces, checked/unchecked exceptions, try-with-resources, `ArrayList`, `HashSet`, `LinkedHashMap`, `ConcurrentHashMap`, comparator-based sorting, wrapper utilities, regular expressions, and Java records are present. See section C for the full syllabus map; queues, tree collections, string builders, multidimensional arrays, and several other requested topics are not used.

### Likely evaluator questions

1. Why use `PreparedStatement`? — It binds SQL values separately from SQL text, preventing values from being interpreted as SQL syntax.
2. How is a password stored? — BCrypt generates a salted hash; login verifies the entered password against the stored hash.
3. How does user isolation work? — The session identifies a user; repository queries include that user's ID; composite report foreign keys enforce same-owner links.
4. How is the percentage computed? — `matched required skills / total required skills * 100`, rounded to two decimal places. For 2 of 3, it is 66.67%.
5. How are missing skills found? — Required skills absent from the resume skill set are collected into a missing set.
6. Why are resume content and skills both stored? — Content supports viewing/editing and re-analysis; skill arrays support matching without re-parsing each read.
7. What happens when a resume is deleted? — Its match reports are deleted through foreign-key cascade.
8. What does try-with-resources do? — It closes JDBC connections, statements, and result sets even when an exception occurs.
9. What is not implemented? — Password recovery and a dedicated saved-job management screen; skill extraction also uses a fixed vocabulary.
10. Which tests were actually completed? — Maven compile/test lifecycle, a focused matching/BCrypt smoke harness, JavaScript syntax and API payload checks; not live MySQL/API acceptance, because this machine lacks working DB credentials.
