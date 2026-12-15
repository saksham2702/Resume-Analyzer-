import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.javalin.Javalin;
import io.javalin.config.JavalinConfig;
import io.javalin.http.Context;
import io.javalin.http.staticfiles.Location;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.regex.Pattern;
import org.mindrot.jbcrypt.BCrypt;

public final class Main {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String SESSION_COOKIE = "CAREERFIT_SESSION";
    private static final long SESSION_LIFETIME_SECONDS = 12 * 60 * 60;
    private static final String[] SKILLS = {
        "Agile", "AWS", "Azure", "Bash", "C#", "C++", "CSS", "Communication",
        "Cybersecurity", "Data Analysis", "Data Analytics", "Docker", "Excel",
        "Express", "Figma", "Git", "GitHub", "GCP", "HTML", "Java", "JavaScript",
        "Kubernetes", "Linux", "Machine Learning", "MongoDB", "MySQL", "Networking",
        "Node.js", "PostgreSQL", "Problem Solving", "Project Management", "Python",
        "React", "REST API", "Spring Boot", "SQL", "TensorFlow", "Testing",
        "TypeScript", "UI/UX"
    };
    private static final Map<String, Pattern> SKILL_PATTERNS = createSkillPatterns();

    private static final CareerFitRepository REPOSITORY = new CareerFitRepository();
    private static final ConcurrentMap<String, Session> SESSIONS = new ConcurrentHashMap<>();

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        Path frontendRoot = findFrontendRoot();
        int port = configuredPort();
        try (Connection connection = DatabaseConnection.getConnection()) {
            if (!connection.isValid(2)) {
                throw new SQLException("The CareerFit MySQL connection is not valid.");
            }
        }
        System.out.println("Connected to the CareerFit MySQL database.");

        Javalin.create(config -> {
            config.jetty.host = "127.0.0.1";
            config.jetty.port = port;
            config.staticFiles.add(frontendRoot.toString(), Location.EXTERNAL);
            configureCors(config);
            configureErrors(config);
            config.routes.get("/api/health", context ->
                    respond(context, 200, Map.of("status", "ok")));
            registerRoutes(config);
        }).start();

        System.out.println("CareerFit Javalin server ready at http://127.0.0.1:" + port + "/");
        System.out.println("Serving frontend from " + frontendRoot);
    }

    private static void registerRoutes(JavalinConfig config) {
        config.routes.post("/api/auth/register", Main::register);
        config.routes.post("/api/auth/login", Main::login);
        config.routes.get("/api/auth/me", context ->
                respond(context, 200, object("user", userResponse(currentUser(context)))));
        config.routes.put("/api/auth/me", Main::updateProfile);
        config.routes.post("/api/auth/password", Main::changePassword);
        config.routes.post("/api/auth/logout", context -> {
            String token = context.cookie(SESSION_COOKIE);
            if (token != null) {
                SESSIONS.remove(token);
            }
            context.header("Set-Cookie", SESSION_COOKIE
                    + "=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax");
            context.status(204);
        });

        config.routes.post("/api/resumes", context -> {
            User user = currentUser(context);
            JsonObject body = readObject(context);
            Resume resume = saveResume(user, null, requiredString(body, "title"),
                    requiredString(body, "content"), optionalStringList(body, "skills"));
            respond(context, 201, object("resume", resumeResponse(resume)));
        });
        config.routes.get("/api/resumes", context -> {
            User user = currentUser(context);
            List<Resume> resumes = REPOSITORY.listResumes(user);
            List<Map<String, Object>> results = new ArrayList<>();
            for (Resume resume : resumes) {
                results.add(resumeResponse(resume));
            }
            respond(context, 200, object("resumes", results));
        });
        config.routes.get("/api/resumes/{id}", context -> {
            User user = currentUser(context);
            Resume resume = REPOSITORY.findResume(user, context.pathParam("id"));
            if (resume == null) {
                throw new ApiError(404, "The requested resume was not found.");
            }
            respond(context, 200, object("resume", resumeResponse(resume)));
        });
        config.routes.put("/api/resumes/{id}", context -> {
            User user = currentUser(context);
            JsonObject body = readObject(context);
            Resume resume = saveResume(user, context.pathParam("id"),
                    requiredString(body, "title"), requiredString(body, "content"),
                    optionalStringList(body, "skills"));
            respond(context, 200, object("resume", resumeResponse(resume)));
        });
        config.routes.delete("/api/resumes/{id}", context -> {
            User user = currentUser(context);
            if (!REPOSITORY.deleteResume(user, context.pathParam("id"))) {
                throw new ApiError(404, "The requested resume was not found.");
            }
            context.status(204);
        });
        config.routes.post("/api/resumes/analyze", context -> {
            User user = currentUser(context);
            JsonObject body = readObject(context);
            String content = requiredString(body, "content");
            if (content.length() > 1_000_000) {
                throw new ApiError(400, "Resume content exceeds the allowed length.");
            }
            List<String> skills = extractSkills(content);
            String id = optionalString(body, "id");
            if (!id.isEmpty()) {
                Resume resume = REPOSITORY.findResume(user, id);
                if (resume == null) {
                    throw new ApiError(404, "The requested resume was not found.");
                }
                if (!resume.getContent().equals(content)) {
                    throw new ApiError(409, "Save the changed resume before analyzing it.");
                }
                if (!REPOSITORY.recordResumeAnalysis(user, id, content)) {
                    throw new ApiError(409, "Save the changed resume before analyzing it.");
                }
            }
            Map<String, Object> result = object("extractedSkills", skills);
            String title = optionalString(body, "title");
            if (!title.isEmpty()) {
                result.put("title", title.trim());
            }
            respond(context, 200, result);
        });

        config.routes.post("/api/jobs", context -> {
            User user = currentUser(context);
            JsonObject body = readObject(context);
            String title = requiredString(body, "title").trim();
            String companyName = optionalString(body, "companyName").trim();
            String description = requiredString(body, "description");
            if (title.length() > 160 || companyName.length() > 160
                    || description.length() > 1_000_000) {
                throw new ApiError(400, "Job details exceed the allowed length.");
            }
            List<String> skills = optionalStringList(body, "requiredSkills");
            if (skills.isEmpty()) {
                skills = extractSkills(description);
            }
            if (skills.isEmpty() || skills.size() > 100) {
                throw new ApiError(422,
                        "A job must have between 1 and 100 required skills.");
            }
            Job job = new Job("pending", title, companyName,
                    description, new HashSet<>(skills));
            job = REPOSITORY.saveJob(user, job);
            respond(context, 201, object("job", jobResponse(job)));
        });
        config.routes.get("/api/jobs", context -> {
            User user = currentUser(context);
            List<Job> jobs = REPOSITORY.listJobs(user);
            List<Map<String, Object>> results = new ArrayList<>();
            for (Job job : jobs) {
                results.add(jobResponse(job));
            }
            respond(context, 200, object("jobs", results));
        });
        config.routes.get("/api/jobs/{id}", context -> {
            Job job = REPOSITORY.findJob(currentUser(context), context.pathParam("id"));
            if (job == null) {
                throw new ApiError(404, "The requested job was not found.");
            }
            respond(context, 200, object("job", jobResponse(job)));
        });

        config.routes.post("/api/match", context -> compare(currentUser(context), context));
        config.routes.post("/api/reports", context -> {
            User user = currentUser(context);
            String id = requiredString(readObject(context), "id").trim();
            MatchReport report = REPOSITORY.findReport(user, id);
            if (report == null) {
                throw new ApiError(404, "The requested report was not found.");
            }
            respond(context, 200, object("report", reportResponse(report)));
        });
        config.routes.get("/api/reports", context -> {
            User user = currentUser(context);
            List<MatchReport> reports = REPOSITORY.listReports(user);
            List<Map<String, Object>> results = new ArrayList<>();
            for (MatchReport report : reports) {
                results.add(reportResponse(report));
            }
            respond(context, 200, object("reports", results));
        });
        config.routes.get("/api/reports/{id}", context -> {
            MatchReport report = REPOSITORY.findReport(currentUser(context), context.pathParam("id"));
            if (report == null) {
                throw new ApiError(404, "The requested report was not found.");
            }
            respond(context, 200, object("report", reportResponse(report)));
        });
    }

    private static void register(Context context) {
        JsonObject body = readObject(context);
        User submittedUser = new User(requiredString(body, "name"), requiredString(body, "email"));
        String password = requiredString(body, "password");
        if (submittedUser.getName().length() > 160 || submittedUser.getEmail().length() > 254) {
            throw new ApiError(400, "Name or email exceeds the allowed length.");
        }
        if (password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiError(400, "Password must contain 8 to 72 UTF-8 bytes.");
        }
        String passwordHash = BCrypt.hashpw(password, BCrypt.gensalt(12));
        User user;
        try {
            user = REPOSITORY.createUser(
                    submittedUser.getName(), submittedUser.getEmail(), passwordHash);
        } catch (SQLException exception) {
            if ("23000".equals(exception.getSQLState())) {
                throw new ApiError(409, "An account with that email already exists.");
            }
            throw new RuntimeException("Could not register the account.", exception);
        }
        respond(context, 201, object("user", userResponse(user)));
    }

    private static void login(Context context) throws SQLException {
        JsonObject body = readObject(context);
        String email = requiredString(body, "email").trim().toLowerCase(Locale.ROOT);
        String password = requiredString(body, "password");
        CareerFitRepository.UserCredentials credentials = REPOSITORY.findCredentialsByEmail(email);
        if (credentials == null || !BCrypt.checkpw(password, credentials.passwordHash())) {
            throw new ApiError(401, "Email or password is incorrect.");
        }
        byte[] tokenBytes = new byte[32];
        RANDOM.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        User user = credentials.user();
        SESSIONS.put(token,
                new Session(user.getId(), Instant.now().plusSeconds(SESSION_LIFETIME_SECONDS)));
        context.header("Set-Cookie", SESSION_COOKIE + "=" + token
                + "; Path=/; Max-Age=" + SESSION_LIFETIME_SECONDS + "; HttpOnly; SameSite=Lax");
        respond(context, 200, object("user", userResponse(user)));
    }

    private static void updateProfile(Context context) throws SQLException {
        User user = currentUser(context);
        JsonObject body = readObject(context);
        User updated;
        try {
            String name = requiredString(body, "name").trim();
            String email = requiredString(body, "email").trim();
            if (name.length() > 160 || email.length() > 254) {
                throw new ApiError(400, "Name or email exceeds the allowed length.");
            }
            updated = REPOSITORY.updateUserProfile(user, name, email);
        } catch (SQLException exception) {
            if ("23000".equals(exception.getSQLState())) {
                throw new ApiError(409, "An account with that email already exists.");
            }
            throw exception;
        }
        if (updated == null) {
            throw new ApiError(404, "The signed-in account is no longer available.");
        }
        respond(context, 200, object("user", userResponse(updated)));
    }

    private static void changePassword(Context context) throws SQLException {
        User user = currentUser(context);
        JsonObject body = readObject(context);
        String currentPassword = requiredString(body, "currentPassword");
        String newPassword = requiredString(body, "newPassword");
        if (newPassword.length() < 8
                || newPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiError(400, "Password must contain 8 to 72 UTF-8 bytes.");
        }
        CareerFitRepository.UserCredentials credentials =
                REPOSITORY.findCredentialsByEmail(user.getEmail());
        if (credentials == null || !BCrypt.checkpw(currentPassword, credentials.passwordHash())) {
            throw new ApiError(401, "The current password is incorrect.");
        }
        REPOSITORY.updatePasswordHash(user, BCrypt.hashpw(newPassword, BCrypt.gensalt(12)));
        String currentToken = context.cookie(SESSION_COOKIE);
        SESSIONS.entrySet().removeIf(entry ->
                entry.getValue().userId.equals(user.getId())
                        && !entry.getKey().equals(currentToken));
        context.status(204);
    }

    private static void compare(User user, Context context) throws SQLException {
        JsonObject body = readObject(context);
        String resumeId = requiredString(body, "resumeId").trim();
        Resume resume = REPOSITORY.findResume(user, resumeId);
        if (resume == null) {
            throw new ApiError(404, "The requested resume was not found.");
        }
        String jobId = optionalString(body, "jobId").trim();
        Job job;
        if (!jobId.isEmpty()) {
            job = REPOSITORY.findJob(user, jobId);
            if (job == null) {
                throw new ApiError(404, "The requested job was not found.");
            }
        } else {
            String jobTitle = requiredString(body, "jobTitle").trim();
            String companyName = optionalString(body, "companyName").trim();
            String description = requiredString(body, "jobDescription");
            if (jobTitle.length() > 160 || companyName.length() > 160
                    || description.length() > 1_000_000) {
                throw new ApiError(400, "Job details exceed the allowed length.");
            }
            List<String> skills = extractSkills(description);
            if (skills.isEmpty()) {
                throw new ApiError(422, "No recognized skills were found in the job description.");
            }
            job = new Job("pending", jobTitle, companyName, description, new HashSet<>(skills));
            job = REPOSITORY.saveJob(user, job);
        }
        MatchReport comparison = new ResumeMatcher().compare(resume, job);
        MatchReport comparisonReport = new MatchReport(
                UUID.randomUUID().toString(), resume.getId(), user.getEmail(),
                resume.getTitle(), job.getTitle(), job.getCompanyName(),
                comparison.getMatchingPercentage(),
                comparison.getMatchedSkills(), comparison.getMissingSkills());
        MatchReport report = REPOSITORY.saveReport(user, resume, job, comparisonReport);
        respond(context, 200, reportResponse(report));
    }

    private static Resume saveResume(User user, String id, String title, String content,
            List<String> additionalSkills)
            throws SQLException {
        if (title.trim().length() > 160 || content.length() > 1_000_000) {
            throw new ApiError(400, "Resume title or content exceeds the allowed length.");
        }
        HashSet<String> skills = new HashSet<>(extractSkills(content));
        skills.addAll(additionalSkills);
        if (skills.size() > 100) {
            throw new ApiError(400, "A resume can contain at most 100 distinct skills.");
        }
        Resume resume = REPOSITORY.saveResume(
                user, id, title.trim(), content, new ArrayList<>(skills));
        if (resume == null) {
            throw new ApiError(404, "The requested resume was not found.");
        }
        return resume;
    }

    private static User currentUser(Context context) throws SQLException {
        String token = context.cookie(SESSION_COOKIE);
        Session session = token == null ? null : SESSIONS.get(token);
        if (session == null || !Instant.now().isBefore(session.expiresAt)) {
            if (token != null) {
                SESSIONS.remove(token);
            }
            throw new ApiError(401, "Sign in to continue.");
        }
        User user = REPOSITORY.findUserById(session.userId);
        if (user == null) {
            SESSIONS.remove(token);
            throw new ApiError(401, "The signed-in account is no longer available.");
        }
        return user;
    }

    private static Map<String, Object> userResponse(User user) {
        return object("id", user.getId(), "name", user.getName(), "email", user.getEmail());
    }

    private static Map<String, Object> resumeResponse(Resume resume) {
        return object("id", resume.getId(), "title", resume.getTitle(),
                "content", resume.getContent(), "skills", displaySkills(resume.getSkills()),
                "createdAt", resume.getCreatedAt(), "updatedAt", resume.getUpdatedAt(),
                "analysisCount", resume.getAnalysisCount(), "analyzedAt", resume.getAnalyzedAt());
    }

    private static Map<String, Object> jobResponse(Job job) {
        return object("id", job.getId(), "title", job.getTitle(),
                "companyName", job.getCompanyName(),
                "description", job.getDescription(),
                "requiredSkills", displaySkills(job.getRequiredSkills()));
    }

    private static Map<String, Object> reportResponse(MatchReport report) {
        List<String> matched = displaySkills(report.getMatchedSkills());
        List<String> missing = displaySkills(report.getMissingSkills());
        Map<String, Object> results = object(
                "overallMatchPercentage", report.getMatchingPercentage(),
                "matchedSkills", matched,
                "missingSkills", missing,
                "totalRequiredSkills", matched.size() + missing.size(),
                "matchedSkillsCount", matched.size(),
                "missingSkillsCount", missing.size());
        return object("id", report.getId(), "resumeId", report.getResumeId(),
                "resumeTitle", report.getResumeName(), "jobTitle", report.getJobTitle(),
                "companyName", report.getCompanyName(), "comparedAt", report.getComparedAt(),
                "overallMatchPercentage", report.getMatchingPercentage(),
                "matchedSkills", matched, "missingSkills", missing, "results", results,
                "savedAt", report.isSaved() ? report.getComparedAt() : null);
    }

    private static JsonObject readObject(Context context) {
        try {
            JsonElement value = JsonParser.parseString(context.body());
            if (!value.isJsonObject()) {
                throw new ApiError(400, "The request body must be a JSON object.");
            }
            return value.getAsJsonObject();
        } catch (JsonParseException exception) {
            throw new ApiError(400, "The request body must contain valid JSON.");
        }
    }

    private static String requiredString(JsonObject body, String key) {
        JsonElement value = body.get(key);
        if (value == null || value.isJsonNull() || !value.isJsonPrimitive()
                || !value.getAsJsonPrimitive().isString() || value.getAsString().trim().isEmpty()) {
            throw new ApiError(400, "The " + key + " field is required.");
        }
        return value.getAsString();
    }

    private static String optionalString(JsonObject body, String key) {
        JsonElement value = body.get(key);
        if (value == null || value.isJsonNull()) {
            return "";
        }
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new ApiError(400, "The " + key + " field must be a string.");
        }
        return value.getAsString();
    }

    private static List<String> optionalStringList(JsonObject body, String key) {
        JsonElement value = body.get(key);
        if (value == null || value.isJsonNull()) {
            return new ArrayList<>();
        }
        if (!value.isJsonArray()) {
            throw new ApiError(400, "The " + key + " field must be a list of strings.");
        }
        List<String> result = new ArrayList<>();
        JsonArray array = value.getAsJsonArray();
        for (JsonElement item : array) {
            if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()
                    || item.getAsString().trim().isEmpty()
                    || item.getAsString().trim().length() > 80
                    || result.size() >= 100) {
                throw new ApiError(400, "The " + key + " field must contain non-empty strings.");
            }
            result.add(item.getAsString().trim());
        }
        return result;
    }

    private static void respond(Context context, int status, Object value) {
        context.status(status);
        context.contentType("application/json; charset=utf-8");
        context.header("Cache-Control", "no-store");
        context.result(GSON.toJson(value));
    }

    private static Map<String, Object> object(Object... values) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int index = 0; index < values.length; index += 2) {
            result.put((String) values[index], values[index + 1]);
        }
        return result;
    }

    private static List<String> extractSkills(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new ApiError(400, "The content field is required.");
        }
        List<String> result = new ArrayList<>();
        for (Map.Entry<String, Pattern> entry : SKILL_PATTERNS.entrySet()) {
            if (entry.getValue().matcher(text).find()) {
                result.add(entry.getKey());
            }
        }
        result.sort(String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    private static List<String> displaySkills(Iterable<String> values) {
        Map<String, String> names = new LinkedHashMap<>();
        for (String skill : SKILLS) {
            names.put(skill.toLowerCase(Locale.ROOT), skill);
        }
        List<String> result = new ArrayList<>();
        for (String skill : values) {
            result.add(names.getOrDefault(skill.toLowerCase(Locale.ROOT), skill));
        }
        result.sort(String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    private static Map<String, Pattern> createSkillPatterns() {
        Map<String, Pattern> patterns = new LinkedHashMap<>();
        for (String skill : SKILLS) {
            String expression = "(?<![\\p{L}\\p{N}])" + Pattern.quote(skill) + "(?![\\p{L}\\p{N}])";
            patterns.put(skill, Pattern.compile(expression, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
        }
        return Collections.unmodifiableMap(patterns);
    }

    private static void configureErrors(JavalinConfig config) {
        config.routes.exception(ApiError.class, (exception, context) ->
                respond(context, exception.status, Map.of("error", exception.getMessage())));
        config.routes.exception(IllegalArgumentException.class, (exception, context) ->
                respond(context, 400, Map.of("error", exception.getMessage())));
        config.routes.exception(Exception.class, (exception, context) -> {
            System.err.println("CareerFit request failed: " + exception.getMessage());
            exception.printStackTrace(System.err);
            respond(context, 500, Map.of(
                    "error", "The CareerFit server could not complete the request."));
        });
        config.routes.error(404, context -> {
            if (context.path().startsWith("/api/")) {
                respond(context, 404, Map.of("error", "The requested API resource was not found."));
            } else {
                context.result("File not found.");
            }
        });
    }

    private static void configureCors(JavalinConfig config) {
        config.routes.before(context -> {
            String origin = context.header("Origin");
            if (origin == null) {
                return;
            }
            if (!isLocalOrigin(origin)) {
                throw new ApiError(403, "Only requests from a local CareerFit page are allowed.");
            }
            context.header("Access-Control-Allow-Origin", origin);
            context.header("Access-Control-Allow-Credentials", "true");
            context.header("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
            context.header("Access-Control-Allow-Headers", "Accept, Content-Type");
            context.header("Vary", "Origin");
        });
        config.routes.options("/*", context -> context.status(204));
    }

    private static boolean isLocalOrigin(String value) {
        try {
            URI origin = URI.create(value);
            String host = origin.getHost();
            return "http".equalsIgnoreCase(origin.getScheme())
                    && host != null
                    && (host.equalsIgnoreCase("localhost") || host.equals("127.0.0.1")
                    || host.equals("::1"))
                    && origin.getRawUserInfo() == null
                    && (origin.getRawPath() == null || origin.getRawPath().isEmpty())
                    && origin.getRawQuery() == null
                    && origin.getRawFragment() == null;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static Path findFrontendRoot() throws IOException {
        Path workingDirectory = Paths.get("").toAbsolutePath().normalize();
        Path[] candidates = {
            workingDirectory.resolve("frontend"),
            workingDirectory.resolve("..").resolve("frontend").normalize(),
            workingDirectory.resolve("..").resolve("SmartResumeAnalyzer").resolve("frontend").normalize(),
            workingDirectory.resolve("SmartResumeAnalyzer").resolve("frontend").normalize()
        };
        for (Path candidate : candidates) {
            if (Files.isDirectory(candidate) && Files.isRegularFile(candidate.resolve("index.html"))) {
                return candidate;
            }
        }
        throw new IOException("Could not find frontend/index.html. Run the server from the project directory.");
    }

    private static int configuredPort() {
        String value = System.getenv("CAREERFIT_PORT");
        if (value == null || value.trim().isEmpty()) {
            return 8080;
        }
        try {
            int port = Integer.parseInt(value.trim());
            if (port < 1 || port > 65535) {
                throw new NumberFormatException("outside valid port range");
            }
            return port;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "CAREERFIT_PORT must be a number from 1 to 65535.", exception);
        }
    }

    private static final class Session {
        private final String userId;
        private final Instant expiresAt;

        private Session(String userId, Instant expiresAt) {
            this.userId = userId;
            this.expiresAt = expiresAt;
        }
    }

    private static final class ApiError extends RuntimeException {
        private final int status;

        private ApiError(int status, String message) {
            super(message);
            this.status = status;
        }
    }
}
