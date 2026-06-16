CREATE TABLE interview_session (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  session_id VARCHAR(64) NOT NULL UNIQUE,
  resume_text MEDIUMTEXT NOT NULL,
  jd_text MEDIUMTEXT NOT NULL,
  status VARCHAR(32) NOT NULL,
  answered_turn_count INT NOT NULL DEFAULT 0,
  max_turns INT NOT NULL DEFAULT 10,
  version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  finished_at DATETIME NULL,
  INDEX idx_interview_session_status (status)
);

CREATE TABLE interview_plan (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  session_id VARCHAR(64) NOT NULL,
  plan_json JSON NOT NULL,
  plan_summary TEXT,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  UNIQUE KEY uk_interview_plan_session (session_id)
);

CREATE TABLE question_turn (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  session_id VARCHAR(64) NOT NULL,
  turn_no INT NOT NULL,
  topic_id VARCHAR(64) NULL,
  topic VARCHAR(128),
  skill_ids_json JSON NOT NULL,
  question TEXT NOT NULL,
  answer MEDIUMTEXT NULL,
  answer_duration_seconds BIGINT NULL,
  status VARCHAR(32) NOT NULL,
  asked_at DATETIME NOT NULL,
  answered_at DATETIME NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  UNIQUE KEY uk_question_turn_session_turn (session_id, turn_no),
  INDEX idx_question_turn_session_status (session_id, status)
);

CREATE TABLE turn_assessment (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  question_turn_id BIGINT NOT NULL,
  correctness INT NOT NULL,
  depth INT NOT NULL,
  project_evidence INT NOT NULL,
  communication INT NOT NULL,
  turn_score DECIMAL(4,2) NOT NULL,
  model_suggestion VARCHAR(32) NOT NULL,
  final_decision VARCHAR(32) NOT NULL,
  next_question TEXT NULL,
  reason TEXT,
  risk_tags_json JSON,
  raw_skill_tags_json JSON,
  skill_ids_json JSON,
  valid_answer BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  UNIQUE KEY uk_turn_assessment_question_turn (question_turn_id),
  CONSTRAINT chk_correctness CHECK (correctness BETWEEN 1 AND 5),
  CONSTRAINT chk_depth CHECK (depth BETWEEN 1 AND 5),
  CONSTRAINT chk_project_evidence CHECK (project_evidence BETWEEN 1 AND 5),
  CONSTRAINT chk_communication CHECK (communication BETWEEN 1 AND 5)
);

CREATE TABLE skill_assessment (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  session_id VARCHAR(64) NOT NULL,
  skill_id VARCHAR(64) NOT NULL,
  skill_name VARCHAR(128) NOT NULL,
  score DECIMAL(4,2) NULL,
  level VARCHAR(32) NOT NULL,
  diagnosis_level VARCHAR(32) NOT NULL,
  evidence TEXT,
  weakness_json JSON,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  UNIQUE KEY uk_skill_assessment_session_skill (session_id, skill_id)
);

CREATE TABLE interview_report (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  session_id VARCHAR(64) NOT NULL,
  match_level VARCHAR(32) NOT NULL,
  skill_coverage INT NOT NULL,
  answer_quality_level VARCHAR(32) NOT NULL,
  confidence_level VARCHAR(32) NOT NULL,
  avg_turn_score DECIMAL(4,2) NOT NULL,
  high_risks_json JSON,
  medium_risks_json JSON,
  low_risks_json JSON,
  evidence_missing_json JSON,
  strengths_json JSON,
  suggestions_json JSON,
  summary TEXT,
  report_json JSON,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  UNIQUE KEY uk_interview_report_session (session_id)
);

CREATE TABLE model_invocation (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  session_id VARCHAR(64),
  purpose VARCHAR(64) NOT NULL,
  model_name VARCHAR(128) NOT NULL,
  input_tokens INT,
  output_tokens INT,
  estimated_cost DECIMAL(10, 6),
  latency_ms BIGINT,
  success BOOLEAN NOT NULL,
  final_failure BOOLEAN NOT NULL DEFAULT FALSE,
  error_code VARCHAR(64),
  error_message TEXT,
  created_at DATETIME NOT NULL,
  INDEX idx_model_invocation_session (session_id),
  INDEX idx_model_invocation_purpose (purpose)
);

CREATE TABLE request_idempotency (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  session_id VARCHAR(64) NOT NULL,
  client_request_id VARCHAR(128) NOT NULL,
  request_type VARCHAR(64) NOT NULL,
  request_hash VARCHAR(128) NOT NULL,
  status VARCHAR(32) NOT NULL,
  response_json JSON NULL,
  error_code VARCHAR(64) NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  UNIQUE KEY uk_idempotency_session_request (session_id, client_request_id, request_type)
);
