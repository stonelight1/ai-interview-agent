CREATE TABLE interview_session (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '自增主键',
  session_id VARCHAR(64) NOT NULL UNIQUE COMMENT '业务会话ID，对外暴露',
  resume_text MEDIUMTEXT NOT NULL COMMENT '用户输入的简历文本',
  jd_text MEDIUMTEXT NOT NULL COMMENT '用户输入的JD文本',
  status VARCHAR(32) NOT NULL COMMENT '面试状态：CREATED、IN_PROGRESS、REPORTING、FINISHED',
  answered_turn_count INT NOT NULL DEFAULT 0 COMMENT '已完成评分的回答轮数',
  max_turns INT NOT NULL DEFAULT 10 COMMENT '固定最大轮数，V0.1 固定为10',
  version BIGINT NOT NULL DEFAULT 0 COMMENT 'JPA乐观锁版本号',
  created_at DATETIME NOT NULL COMMENT '创建时间',
  updated_at DATETIME NOT NULL COMMENT '更新时间',
  finished_at DATETIME NULL COMMENT '报告生成完成时间',
  INDEX idx_interview_session_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='面试会话表';

CREATE TABLE interview_plan (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '自增主键',
  session_id VARCHAR(64) NOT NULL COMMENT '业务会话ID',
  plan_json JSON NOT NULL COMMENT '完整面试计划JSON，包含resumeProfile、jobProfile、requiredSkillSet和topics',
  plan_summary TEXT COMMENT '面试计划摘要',
  created_at DATETIME NOT NULL COMMENT '创建时间',
  updated_at DATETIME NOT NULL COMMENT '更新时间',
  UNIQUE KEY uk_interview_plan_session (session_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='面试计划表';

CREATE TABLE question_turn (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '自增主键',
  session_id VARCHAR(64) NOT NULL COMMENT '业务会话ID',
  turn_no INT NOT NULL COMMENT '题目轮次，固定范围为1到10',
  topic_id VARCHAR(64) NULL COMMENT '本题所属面试主题ID',
  topic VARCHAR(128) COMMENT '本题所属面试主题名称',
  skill_ids_json JSON NOT NULL COMMENT '本题实际考察的标准化技能ID集合',
  question TEXT NOT NULL COMMENT '题目文本',
  answer MEDIUMTEXT NULL COMMENT '用户回答文本',
  answer_duration_seconds BIGINT NULL COMMENT '回答耗时，秒',
  status VARCHAR(32) NOT NULL COMMENT '题目状态：WAITING_ANSWER、ASSESSING、ASSESSED',
  asked_at DATETIME NOT NULL COMMENT '题目生成时间',
  answered_at DATETIME NULL COMMENT '回答提交时间',
  created_at DATETIME NOT NULL COMMENT '创建时间',
  updated_at DATETIME NOT NULL COMMENT '更新时间',
  UNIQUE KEY uk_question_turn_session_turn (session_id, turn_no),
  INDEX idx_question_turn_session_status (session_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='面试题目轮次表';

CREATE TABLE turn_assessment (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '自增主键',
  question_turn_id BIGINT NOT NULL COMMENT '关联question_turn.id',
  correctness INT NOT NULL COMMENT '正确性评分，范围1到5，由应用层校验',
  depth INT NOT NULL COMMENT '回答深度评分，范围1到5，由应用层校验',
  project_evidence INT NOT NULL COMMENT '项目证据评分，范围1到5，由应用层校验',
  communication INT NOT NULL COMMENT '表达清晰度评分，范围1到5，由应用层校验',
  turn_score DECIMAL(4,2) NOT NULL COMMENT '本轮加权总分',
  model_suggestion VARCHAR(32) NOT NULL COMMENT '模型建议：FOLLOW_UP或NEXT_TOPIC',
  final_decision VARCHAR(32) NOT NULL COMMENT 'Java状态机最终决策',
  next_question TEXT NULL COMMENT '模型建议的下一题，仅作记录',
  reason TEXT COMMENT '评分原因',
  risk_tags_json JSON COMMENT '模型返回的风险标签',
  raw_skill_tags_json JSON COMMENT '模型返回的原始技能标签',
  skill_ids_json JSON COMMENT '本轮回答命中的标准化技能ID集合，用于能力分聚合',
  valid_answer BOOLEAN NOT NULL DEFAULT TRUE COMMENT '是否为有效回答',
  created_at DATETIME NOT NULL COMMENT '创建时间',
  updated_at DATETIME NOT NULL COMMENT '更新时间',
  UNIQUE KEY uk_turn_assessment_question_turn (question_turn_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='单轮回答评分表';

CREATE TABLE skill_assessment (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '自增主键',
  session_id VARCHAR(64) NOT NULL COMMENT '业务会话ID',
  skill_id VARCHAR(64) NOT NULL COMMENT '标准化技能ID',
  skill_name VARCHAR(128) NOT NULL COMMENT '技能名称',
  score DECIMAL(4,2) NULL COMMENT '技能聚合得分，未覆盖时为空',
  level VARCHAR(32) NOT NULL COMMENT '能力等级文本',
  diagnosis_level VARCHAR(32) NOT NULL COMMENT '诊断等级：STRENGTH、PASS、LOW_RISK、MEDIUM_RISK、HIGH_RISK、EVIDENCE_MISSING',
  evidence TEXT COMMENT '诊断证据说明',
  weakness_json JSON COMMENT '薄弱点JSON',
  created_at DATETIME NOT NULL COMMENT '创建时间',
  updated_at DATETIME NOT NULL COMMENT '更新时间',
  UNIQUE KEY uk_skill_assessment_session_skill (session_id, skill_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='技能诊断表';

CREATE TABLE interview_report (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '自增主键',
  session_id VARCHAR(64) NOT NULL COMMENT '业务会话ID',
  match_level VARCHAR(32) NOT NULL COMMENT '整体匹配等级',
  skill_coverage INT NOT NULL COMMENT '技能覆盖率，按coveredSkillSet与requiredSkillSet交集计算',
  answer_quality_level VARCHAR(32) NOT NULL COMMENT '回答质量等级',
  confidence_level VARCHAR(32) NOT NULL COMMENT '报告置信度等级',
  avg_turn_score DECIMAL(4,2) NOT NULL COMMENT '平均轮次得分',
  high_risks_json JSON COMMENT '高风险技能ID列表',
  medium_risks_json JSON COMMENT '中风险技能ID列表',
  low_risks_json JSON COMMENT '低风险技能ID列表',
  evidence_missing_json JSON COMMENT '证据不足技能ID列表',
  strengths_json JSON COMMENT '优势技能ID列表',
  suggestions_json JSON COMMENT '复习建议列表',
  summary TEXT COMMENT '报告摘要',
  report_json JSON COMMENT '完整报告明细JSON',
  created_at DATETIME NOT NULL COMMENT '创建时间',
  updated_at DATETIME NOT NULL COMMENT '更新时间',
  UNIQUE KEY uk_interview_report_session (session_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='面试报告表';

CREATE TABLE model_invocation (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '自增主键',
  session_id VARCHAR(64) COMMENT '业务会话ID',
  purpose VARCHAR(64) NOT NULL COMMENT '模型调用目的',
  model_name VARCHAR(128) NOT NULL COMMENT '模型名称',
  input_tokens INT COMMENT '输入token数量',
  output_tokens INT COMMENT '输出token数量',
  estimated_cost DECIMAL(10, 6) COMMENT '预估成本',
  latency_ms BIGINT COMMENT '调用耗时，毫秒',
  success BOOLEAN NOT NULL COMMENT '是否调用成功',
  final_failure BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否为最终失败',
  error_code VARCHAR(64) COMMENT '错误码',
  error_message TEXT COMMENT '错误信息',
  created_at DATETIME NOT NULL COMMENT '创建时间',
  INDEX idx_model_invocation_session (session_id),
  INDEX idx_model_invocation_purpose (purpose)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='模型调用记录表，V0.1预留';

CREATE TABLE request_idempotency (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '自增主键',
  session_id VARCHAR(64) NOT NULL COMMENT '业务会话ID',
  client_request_id VARCHAR(128) NOT NULL COMMENT '客户端请求ID',
  request_type VARCHAR(64) NOT NULL COMMENT '请求类型，例如SUBMIT_ANSWER',
  request_hash VARCHAR(128) NOT NULL COMMENT '请求内容哈希，用于识别同一幂等键下的不同内容',
  status VARCHAR(32) NOT NULL COMMENT '幂等状态：PROCESSING、SUCCEEDED、FAILED',
  response_json JSON NULL COMMENT '成功响应JSON，用于幂等重放',
  error_code VARCHAR(64) NULL COMMENT '失败错误码',
  created_at DATETIME NOT NULL COMMENT '创建时间',
  updated_at DATETIME NOT NULL COMMENT '更新时间',
  UNIQUE KEY uk_idempotency_session_request (session_id, client_request_id, request_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='请求幂等表';
