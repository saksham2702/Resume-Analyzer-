import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

public final class CareerFitRepository {
    private static final Gson GSON = new Gson();

    public record UserCredentials(User user, String passwordHash) {
    }

    public User createUser(String name, String email, String passwordHash) throws SQLException {
        String sql = "INSERT INTO users (name, email, `password`) VALUES (?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setString(2, email.toLowerCase(Locale.ROOT));
            statement.setString(3, passwordHash);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The database did not return the new user ID.");
                }
                return new User(String.valueOf(keys.getLong(1)), name, email);
            }
        }
    }

    public UserCredentials findCredentialsByEmail(String email) throws SQLException {
        String sql = "SELECT user_id, name, email, `password` FROM users WHERE email = ?";
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email.toLowerCase(Locale.ROOT));
            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    return null;
                }
                User user = new User(String.valueOf(results.getLong("user_id")),
                        results.getString("name"), results.getString("email"));
                return new UserCredentials(user, results.getString("password"));
            }
        }
    }

    public User findUserById(String id) throws SQLException {
        String sql = "SELECT user_id, name, email FROM users WHERE user_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, parseId(id));
            try (ResultSet results = statement.executeQuery()) {
                return results.next() ? readUser(results) : null;
            }
        }
    }

    public User updateUserProfile(User user, String name, String email) throws SQLException {
        String sql = "UPDATE users SET name = ?, email = ? WHERE user_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            statement.setString(2, email.toLowerCase(Locale.ROOT));
            statement.setLong(3, parseId(user.getId()));
            statement.executeUpdate();
        }
        return findUserById(user.getId());
    }

    public void updatePasswordHash(User user, String passwordHash) throws SQLException {
        String sql = "UPDATE users SET `password` = ? WHERE user_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, passwordHash);
            statement.setLong(2, parseId(user.getId()));
            if (statement.executeUpdate() != 1) {
                throw new SQLException("The signed-in user could not be updated.");
            }
        }
    }

    public Resume saveResume(User owner, String id, String title, String content,
            List<String> skills) throws SQLException {
        long userId = parseId(owner.getId());
        if (id == null) {
            String sql = "INSERT INTO resumes "
                    + "(user_id, resume_title, resume_content, skills) VALUES (?, ?, ?, ?)";
            long resumeId;
            try (Connection connection = DatabaseConnection.getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setLong(1, userId);
                statement.setString(2, title);
                statement.setString(3, content);
                statement.setString(4, GSON.toJson(skills));
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("The database did not return the new resume ID.");
                    }
                    resumeId = keys.getLong(1);
                }
            }
            return findResume(owner, String.valueOf(resumeId));
        }

        Resume existing = findResume(owner, id);
        if (existing == null) {
            return null;
        }
        boolean contentChanged = !existing.getContent().equals(content);
        String sql = "UPDATE resumes SET resume_title = ?, resume_content = ?, skills = ?, "
                + "analysis_count = IF(?, 0, analysis_count), "
                + "analyzed_at = IF(?, NULL, analyzed_at) "
                + "WHERE resume_id = ? AND user_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, title);
            statement.setString(2, content);
            statement.setString(3, GSON.toJson(skills));
            statement.setBoolean(4, contentChanged);
            statement.setBoolean(5, contentChanged);
            statement.setLong(6, parseId(id));
            statement.setLong(7, userId);
            statement.executeUpdate();
        }
        return findResume(owner, id);
    }

    public List<Resume> listResumes(User owner) throws SQLException {
        String sql = resumeSelect() + " WHERE r.user_id = ? ORDER BY r.updated_at DESC";
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, parseId(owner.getId()));
            try (ResultSet results = statement.executeQuery()) {
                List<Resume> resumes = new ArrayList<>();
                while (results.next()) {
                    resumes.add(readResume(results));
                }
                return resumes;
            }
        }
    }

    public Resume findResume(User owner, String id) throws SQLException {
        String sql = resumeSelect() + " WHERE r.user_id = ? AND r.resume_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, parseId(owner.getId()));
            statement.setLong(2, parseId(id));
            try (ResultSet results = statement.executeQuery()) {
                return results.next() ? readResume(results) : null;
            }
        }
    }

    public boolean deleteResume(User owner, String id) throws SQLException {
        String sql = "DELETE FROM resumes WHERE user_id = ? AND resume_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, parseId(owner.getId()));
            statement.setLong(2, parseId(id));
            return statement.executeUpdate() > 0;
        }
    }

    public boolean recordResumeAnalysis(User owner, String id, String content) throws SQLException {
        String sql = "UPDATE resumes SET analysis_count = analysis_count + 1, "
                + "analyzed_at = CURRENT_TIMESTAMP, updated_at = updated_at "
                + "WHERE user_id = ? AND resume_id = ? AND resume_content = ?";
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, parseId(owner.getId()));
            statement.setLong(2, parseId(id));
            statement.setString(3, content);
            return statement.executeUpdate() > 0;
        }
    }

    public Job saveJob(User owner, Job job) throws SQLException {
        String sql = "INSERT INTO jobs "
                + "(user_id, job_title, company_name, job_description, required_skills) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, parseId(owner.getId()));
            statement.setString(2, job.getTitle());
            statement.setString(3, job.getCompanyName());
            statement.setString(4, job.getDescription());
            statement.setString(5, GSON.toJson(job.getRequiredSkills()));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The database did not return the new job ID.");
                }
                return new Job(String.valueOf(keys.getLong(1)), job.getTitle(),
                        job.getCompanyName(), job.getDescription(), job.getRequiredSkills());
            }
        }
    }

    public List<Job> listJobs(User owner) throws SQLException {
        String sql = "SELECT job_id, job_title, company_name, job_description, required_skills "
                + "FROM jobs WHERE user_id = ? ORDER BY job_title";
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, parseId(owner.getId()));
            try (ResultSet results = statement.executeQuery()) {
                List<Job> jobs = new ArrayList<>();
                while (results.next()) {
                    jobs.add(readJob(results));
                }
                return jobs;
            }
        }
    }

    public Job findJob(User owner, String id) throws SQLException {
        String sql = "SELECT job_id, job_title, company_name, job_description, required_skills "
                + "FROM jobs WHERE user_id = ? AND job_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, parseId(owner.getId()));
            statement.setLong(2, parseId(id));
            try (ResultSet results = statement.executeQuery()) {
                return results.next() ? readJob(results) : null;
            }
        }
    }

    public MatchReport saveReport(User owner, Resume resume, Job job, MatchReport report)
            throws SQLException {
        String sql = "INSERT INTO match_reports "
                + "(user_id, resume_id, job_id, matching_percentage, missing_skills) "
                + "VALUES (?, ?, ?, ?, ?)";
        long reportId;
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, parseId(owner.getId()));
            statement.setLong(2, parseId(resume.getId()));
            statement.setLong(3, parseId(job.getId()));
            statement.setBigDecimal(4, java.math.BigDecimal.valueOf(report.getMatchingPercentage()));
            statement.setString(5, GSON.toJson(report.getMissingSkills()));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The database did not return the new report ID.");
                }
                reportId = keys.getLong(1);
            }
        }
        return findReport(owner, String.valueOf(reportId));
    }

    public List<MatchReport> listReports(User owner) throws SQLException {
        String sql = reportSelect() + " WHERE r.user_id = ? ORDER BY r.created_at DESC";
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, parseId(owner.getId()));
            try (ResultSet results = statement.executeQuery()) {
                List<MatchReport> reports = new ArrayList<>();
                while (results.next()) {
                    reports.add(readReport(results));
                }
                return reports;
            }
        }
    }

    public MatchReport findReport(User owner, String id) throws SQLException {
        String sql = reportSelect() + " WHERE r.user_id = ? AND r.report_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, parseId(owner.getId()));
            statement.setLong(2, parseId(id));
            try (ResultSet results = statement.executeQuery()) {
                return results.next() ? readReport(results) : null;
            }
        }
    }

    private static String resumeSelect() {
        return "SELECT r.resume_id, r.resume_title, r.resume_content, r.skills, "
                + "r.created_at, r.updated_at, r.analysis_count, r.analyzed_at, u.email "
                + "FROM resumes r JOIN users u ON u.user_id = r.user_id";
    }

    private static String reportSelect() {
        return "SELECT r.report_id, r.resume_id, u.email, "
                + "res.resume_title, "
                + "j.job_title, j.company_name, j.required_skills, "
                + "r.matching_percentage, r.missing_skills, r.created_at "
                + "FROM match_reports r "
                + "JOIN users u ON u.user_id = r.user_id "
                + "JOIN resumes res ON res.resume_id = r.resume_id "
                + "JOIN jobs j ON j.job_id = r.job_id";
    }

    private static User readUser(ResultSet results) throws SQLException {
        return new User(String.valueOf(results.getLong("user_id")),
                results.getString("name"), results.getString("email"));
    }

    private static Resume readResume(ResultSet results) throws SQLException {
        Timestamp analyzedAt = results.getTimestamp("analyzed_at");
        return new Resume(String.valueOf(results.getLong("resume_id")),
                results.getString("email"), results.getString("resume_title"),
                results.getString("resume_content"), readSkills(results.getString("skills")),
                timestampString(results.getTimestamp("created_at")),
                timestampString(results.getTimestamp("updated_at")),
                results.getInt("analysis_count"),
                analyzedAt == null ? null : analyzedAt.toInstant().toString());
    }

    private static Job readJob(ResultSet results) throws SQLException {
        return new Job(String.valueOf(results.getLong("job_id")),
                results.getString("job_title"), results.getString("company_name"),
                results.getString("job_description"),
                readSkills(results.getString("required_skills")));
    }

    private static MatchReport readReport(ResultSet results) throws SQLException {
        HashSet<String> missingSkills = readSkills(results.getString("missing_skills"));
        HashSet<String> matchedSkills = readSkills(results.getString("required_skills"));
        matchedSkills.removeAll(missingSkills);
        Timestamp createdAt = results.getTimestamp("created_at");
        MatchReport report = new MatchReport(
                String.valueOf(results.getLong("report_id")),
                String.valueOf(results.getLong("resume_id")),
                results.getString("email"),
                results.getString("resume_title"),
                results.getString("job_title"),
                results.getString("company_name"),
                results.getBigDecimal("matching_percentage").doubleValue(),
                matchedSkills, missingSkills, createdAt.toLocalDateTime());
        report.setSaved(true);
        return report;
    }

    private static HashSet<String> readSkills(String json) {
        HashSet<String> skills = new HashSet<>();
        for (JsonElement skill : JsonParser.parseString(json).getAsJsonArray()) {
            skills.add(skill.getAsString());
        }
        return skills;
    }

    private static String timestampString(Timestamp timestamp) {
        return timestamp.toInstant().toString();
    }

    private static long parseId(String id) {
        try {
            long value = Long.parseLong(id);
            if (value <= 0) {
                throw new NumberFormatException("ID must be positive.");
            }
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("The requested ID is invalid.", exception);
        }
    }
}
