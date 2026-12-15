import java.time.Instant;
import java.util.HashSet;
import java.util.Locale;
import java.util.UUID;

public final class Resume {
    private final String id;
    private final String ownerEmail;
    private String fullName;
    private String summary;
    private String content;
    private final HashSet<String> skills;
    private final String createdAt;
    private String updatedAt;
    private int analysisCount;
    private String analyzedAt;

    public Resume(String ownerEmail, String fullName, String summary) {
        this(UUID.randomUUID().toString(), ownerEmail, fullName, summary,
                new HashSet<>(), Instant.now().toString(), Instant.now().toString(), 0, null);
    }

    public Resume(String id, String ownerEmail, String title, String content, HashSet<String> skills,
            String createdAt, String updatedAt, int analysisCount, String analyzedAt) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Resume ID cannot be empty.");
        }
        if (ownerEmail == null || ownerEmail.trim().isEmpty()) {
            throw new IllegalArgumentException("Resume must belong to a user.");
        }
        if (skills == null) {
            throw new IllegalArgumentException("Resume skills cannot be null.");
        }
        this.id = id.trim();
        this.ownerEmail = ownerEmail.trim().toLowerCase(Locale.ROOT);
        this.skills = new HashSet<>();
        this.createdAt = createdAt == null ? Instant.now().toString() : createdAt;
        String storedUpdatedAt = updatedAt == null ? this.createdAt : updatedAt;
        setFullName(title);
        setContent(content);
        setSkills(skills);
        this.updatedAt = storedUpdatedAt;
        setAnalysisCount(analysisCount);
        this.analyzedAt = analyzedAt;
    }

    public String getId() {
        return id;
    }

    public String getOwnerEmail() {
        return ownerEmail;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new IllegalArgumentException("Resume name cannot be empty.");
        }
        this.fullName = fullName.trim();
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        if (summary == null || summary.trim().isEmpty()) {
            throw new IllegalArgumentException("Resume summary cannot be empty.");
        }
        this.summary = summary.trim();
    }

    public String getTitle() {
        return fullName;
    }

    public void setTitle(String title) {
        setFullName(title);
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("Resume content cannot be empty.");
        }
        this.content = content;
        this.summary = content.trim();
        touch();
    }

    public HashSet<String> getSkills() {
        return new HashSet<>(skills);
    }

    public void setSkills(HashSet<String> newSkills) {
        if (newSkills == null) {
            throw new IllegalArgumentException("Skill list cannot be null.");
        }
        skills.clear();
        addSkills(newSkills);
    }

    public void addSkill(String skill) {
        if (skill == null || skill.trim().isEmpty()) {
            throw new IllegalArgumentException("Skill cannot be empty.");
        }
        skills.add(skill.trim().toLowerCase(Locale.ROOT));
    }

    public void addSkills(HashSet<String> newSkills) {
        if (newSkills == null) {
            throw new IllegalArgumentException("Skill list cannot be null.");
        }
        for (String skill : newSkills) {
            addSkill(skill);
        }
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public int getAnalysisCount() {
        return analysisCount;
    }

    public void setAnalysisCount(int analysisCount) {
        if (analysisCount < 0) {
            throw new IllegalArgumentException("Analysis count cannot be negative.");
        }
        this.analysisCount = analysisCount;
    }

    public String getAnalyzedAt() {
        return analyzedAt;
    }

    public void recordAnalysis() {
        analysisCount++;
        analyzedAt = Instant.now().toString();
    }

    public void resetAnalysis() {
        analysisCount = 0;
        analyzedAt = null;
    }

    private void touch() {
        updatedAt = Instant.now().toString();
    }
}
