CREATE DATABASE IF NOT EXISTS careerfit
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE careerfit;

CREATE TABLE IF NOT EXISTS users (
  user_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  name VARCHAR(160) NOT NULL,
  email VARCHAR(254) NOT NULL,
  `password` VARCHAR(60) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id),
  UNIQUE KEY uq_users_email (email)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS resumes (
  resume_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  resume_title VARCHAR(160) NOT NULL,
  resume_content LONGTEXT NOT NULL,
  skills JSON NOT NULL,
  analysis_count INT UNSIGNED NOT NULL DEFAULT 0,
  analyzed_at TIMESTAMP NULL DEFAULT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (resume_id),
  UNIQUE KEY uq_resumes_user_resume (user_id, resume_id),
  KEY idx_resumes_user_updated (user_id, updated_at),
  CONSTRAINT fk_resumes_user
    FOREIGN KEY (user_id) REFERENCES users (user_id)
    ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS jobs (
  job_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  job_title VARCHAR(160) NOT NULL,
  company_name VARCHAR(160) NOT NULL DEFAULT '',
  job_description LONGTEXT NOT NULL,
  required_skills JSON NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (job_id),
  UNIQUE KEY uq_jobs_user_job (user_id, job_id),
  KEY idx_jobs_user_created (user_id, created_at),
  CONSTRAINT fk_jobs_user
    FOREIGN KEY (user_id) REFERENCES users (user_id)
    ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS match_reports (
  report_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  resume_id BIGINT UNSIGNED NOT NULL,
  job_id BIGINT UNSIGNED NOT NULL,
  matching_percentage DECIMAL(5,2) NOT NULL,
  missing_skills JSON NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (report_id),
  KEY idx_reports_user_created (user_id, created_at),
  KEY idx_reports_resume (resume_id),
  KEY idx_reports_job (job_id),
  CONSTRAINT chk_reports_matching_percentage
    CHECK (matching_percentage >= 0 AND matching_percentage <= 100),
  CONSTRAINT fk_reports_user
    FOREIGN KEY (user_id) REFERENCES users (user_id)
    ON DELETE CASCADE,
  CONSTRAINT fk_reports_resume
    FOREIGN KEY (user_id, resume_id) REFERENCES resumes (user_id, resume_id)
    ON DELETE CASCADE,
  CONSTRAINT fk_reports_job
    FOREIGN KEY (user_id, job_id) REFERENCES jobs (user_id, job_id)
    ON DELETE CASCADE
) ENGINE=InnoDB;
