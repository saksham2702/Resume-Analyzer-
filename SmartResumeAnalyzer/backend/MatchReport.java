import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.UUID;

public final class MatchReport {
    private final String id;
    private final String resumeId;
    private final String ownerEmail;
    private final String resumeName;
    private final String jobTitle;
    private final String companyName;
    private final double matchingPercentage;
    private final HashSet<String> matchedSkills;
    private final HashSet<String> missingSkills;
    private final LocalDateTime createdAt;
    private volatile boolean saved;

    public MatchReport(String ownerEmail, String resumeName, String jobTitle, double matchingPercentage,
            HashSet<String> matchedSkills, HashSet<String> missingSkills) {
        this(UUID.randomUUID().toString(), "", ownerEmail, resumeName, jobTitle, "",
                matchingPercentage, matchedSkills, missingSkills);
    }

    public MatchReport(String id, String resumeId, String ownerEmail, String resumeName, String jobTitle,
            String companyName, double matchingPercentage, HashSet<String> matchedSkills,
            HashSet<String> missingSkills) {
        this(id, resumeId, ownerEmail, resumeName, jobTitle, companyName,
                matchingPercentage, matchedSkills, missingSkills, LocalDateTime.now());
    }

    public MatchReport(String id, String resumeId, String ownerEmail, String resumeName, String jobTitle,
            String companyName, double matchingPercentage, HashSet<String> matchedSkills,
            HashSet<String> missingSkills, LocalDateTime createdAt) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Report ID cannot be empty.");
        }
        if (ownerEmail == null || ownerEmail.trim().isEmpty()) {
            throw new IllegalArgumentException("Report must belong to a user.");
        }
        if (resumeName == null || resumeName.trim().isEmpty()) {
            throw new IllegalArgumentException("Resume name cannot be empty.");
        }
        if (jobTitle == null || jobTitle.trim().isEmpty()) {
            throw new IllegalArgumentException("Job title cannot be empty.");
        }
        if (Double.isNaN(matchingPercentage) || matchingPercentage < 0.0
                || matchingPercentage > 100.0) {
            throw new IllegalArgumentException("Matching percentage must be between 0 and 100.");
        }
        if (matchedSkills == null || missingSkills == null) {
            throw new IllegalArgumentException("Skill lists cannot be null.");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("Report creation time cannot be null.");
        }
        this.id = id.trim();
        this.resumeId = resumeId == null ? "" : resumeId.trim();
        this.ownerEmail = ownerEmail.trim().toLowerCase(java.util.Locale.ROOT);
        this.resumeName = resumeName.trim();
        this.jobTitle = jobTitle.trim();
        this.companyName = companyName == null ? "" : companyName.trim();
        this.matchingPercentage = matchingPercentage;
        this.matchedSkills = new HashSet<>(matchedSkills);
        this.missingSkills = new HashSet<>(missingSkills);
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public String getResumeId() {
        return resumeId;
    }

    public String getOwnerEmail() {
        return ownerEmail;
    }

    public String getResumeName() {
        return resumeName;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public String getCompanyName() {
        return companyName;
    }

    public double getMatchingPercentage() {
        return matchingPercentage;
    }

    public HashSet<String> getMatchedSkills() {
        return new HashSet<>(matchedSkills);
    }

    public HashSet<String> getMissingSkills() {
        return new HashSet<>(missingSkills);
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getComparedAt() {
        return createdAt.toString();
    }

    public boolean isSaved() {
        return saved;
    }

    public void setSaved(boolean saved) {
        this.saved = saved;
    }
}
