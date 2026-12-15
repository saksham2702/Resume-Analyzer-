"use strict";

(function () {
  const api = window.CareerFitApi;

  function newestFirst(records, dateKey) {
    return records.slice().sort((left, right) =>
      Date.parse(right[dateKey] || "") - Date.parse(left[dateKey] || "")
    );
  }

  async function getDashboard() {
    const [userResponse, resumeResponse, reportResponse] = await Promise.all([
      api.request("/api/auth/me"),
      api.request("/api/resumes"),
      api.request("/api/reports")
    ]);
    const resumes = newestFirst(resumeResponse.resumes, "updatedAt");
    const matches = newestFirst(reportResponse.reports, "comparedAt");
    const analyzedResumes = resumes.filter((resume) => Number(resume.analysisCount) > 0);
    const activities = [
      ...resumes.map((resume) => ({
        type: resume.analyzedAt ? "resume_analysis" : "resume_saved",
        title: resume.analyzedAt ? "Resume analyzed" : "Resume saved",
        resumeName: resume.title,
        date: resume.analyzedAt || resume.updatedAt || resume.createdAt
      })),
      ...matches.map((match) => ({
        type: "job_comparison",
        title: "Job comparison",
        resumeName: match.resumeTitle,
        jobTitle: match.jobTitle,
        date: match.comparedAt
      }))
    ].sort((left, right) => Date.parse(right.date || "") - Date.parse(left.date || ""));
    const latestAnalysis = newestFirst(
      resumes.filter((resume) => resume.analyzedAt),
      "analyzedAt"
    )[0];
    const averageMatchScore = matches.length
      ? matches.reduce((total, match) => total + match.overallMatchPercentage, 0) / matches.length
      : null;

    return {
      userName: userResponse.user.name,
      totalResumes: resumes.length,
      resumesAnalyzed: analyzedResumes.length,
      jobComparisons: matches.length,
      savedResults: matches.length,
      averageMatchScore,
      mostRecentlyAnalyzedResume: latestAnalysis
        ? { name: latestAnalysis.title, analyzedAt: latestAnalysis.analyzedAt }
        : null,
      mostRecentComparison: matches[0] || null,
      recentActivity: activities.slice(0, 6)
    };
  }

  window.CareerFitService = {
    getCurrentUser() {
      return api.request("/api/auth/me").then((response) => response.user);
    },
    updateProfile(profile) {
      return api.request("/api/auth/me", {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(profile)
      }).then((response) => response.user);
    },
    changePassword(passwords) {
      return api.request("/api/auth/password", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(passwords)
      });
    },
    logout() {
      return api.request("/api/auth/logout", { method: "POST" });
    },
    getDashboard,
    listResumes() {
      return api.request("/api/resumes");
    },
    getResume(id) {
      return api.request(`/api/resumes/${encodeURIComponent(id)}`);
    },
    saveResume(resume) {
      const updating = resume && resume.id != null;
      const path = updating
        ? `/api/resumes/${encodeURIComponent(resume.id)}`
        : "/api/resumes";
      return api.request(path, {
        method: updating ? "PUT" : "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          title: resume.title,
          content: resume.content,
          skills: Array.isArray(resume.skills) ? resume.skills : []
        })
      }).then((response) => response.resume);
    },
    analyzeResume(resume) {
      return api.request("/api/resumes/analyze", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          id: resume.id || "",
          title: resume.title,
          content: resume.content
        })
      });
    },
    deleteResume(id) {
      return api.request(`/api/resumes/${encodeURIComponent(id)}`, { method: "DELETE" });
    },
    listJobs() {
      return api.request("/api/jobs");
    },
    getJob(id) {
      return api.request(`/api/jobs/${encodeURIComponent(id)}`);
    },
    saveJob(job) {
      return api.request("/api/jobs", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(job)
      }).then((response) => response.job);
    },
    compareJob(comparison) {
      return this.saveJob({
        title: comparison.jobTitle,
        companyName: comparison.companyName || "",
        description: comparison.jobDescription,
        requiredSkills: Array.isArray(comparison.requiredSkills)
          ? comparison.requiredSkills
          : []
      }).then((job) => api.request("/api/match", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          resumeId: String(comparison.resumeId),
          jobId: String(job.id)
        })
      }));
    },
    getMatch(id) {
      return api.request(`/api/reports/${encodeURIComponent(id)}`)
        .then((response) => ({ match: response.report }));
    },
    listMatches() {
      return api.request("/api/reports")
        .then((response) => ({ matches: response.reports }));
    }
  };
})();
