# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 项目概述

AI Java 面试引擎 V0.1 后端。
- **技术栈**: Java 21, Spring Boot 3.3.12, JPA, Flyway, MySQL 5.7
- **构建工具**: Maven 3.9+
- **测试数据库**: H2 (内存模式，MySQL 兼容)

## 构建与开发命令

```bash
# 编译
mvn compile

# 运行全部测试
mvn test

# 运行单个测试类
mvn test -Dtest=InterviewEngineIntegrationTest

# 运行单个测试方法
mvn test -Dtest=InterviewEngineIntegrationTest#completesTenTurnsAndGeneratesReport

# 使用 test  profile 运行（使用 H2）
mvn test -Dspring.profiles.active=test

# 打包
mvn package

# 启动应用（需要 MySQL）
mvn spring-boot:run
```

## 架构

### 接口流程

```
POST /api/interviews                    -> startInterview(resumeText, jdText)
POST /api/interviews/{id}/turns         -> submitAnswer(sessionId, answer, clientRequestId)
GET  /api/interviews/{id}               -> getState(sessionId)
POST /api/interviews/{id}/report        -> generateReport(sessionId)
POST /api/interviews/{id}/report/retry  -> generateReport(sessionId) (幂等重试)
GET  /api/interviews/{id}/report        -> getReport(sessionId)
```

### 核心领域概念

- **面试 (Interview)**: 一次会话，固定 10 轮。状态流转: `IN_PROGRESS` → `REPORTING` → `FINISHED`。
- **轮次 (Turn)**: 一问一答一评分的完整周期。轮次状态: `WAITING_ANSWER` → `ASSESSING` → `ASSESSED`。
- **主题 (Topic)**: 面试考察主题（如 JAVA_CORE、SPRING_CORE）。分为 `core`（核心必考）和非核心。
- **技能 (Skill)**: 通过 `SkillId` 枚举标准化。`SkillNormalizer` 将模型返回的原始标签映射为规范的 `SkillId`。
- **评估 (Assessment)**: 每轮 4 个维度的评分（correctness、depth、projectEvidence、communication），每项 1-5 分。
- **诊断 (Diagnosis)**: 每项技能的最终分类 — `STRENGTH`、`PASS`、`LOW_RISK`、`MEDIUM_RISK`、`HIGH_RISK`、`EVIDENCE_MISSING`。

### 关键组件

| 组件 | 职责 |
|-----------|---------------|
| `InterviewEngine` / `DefaultInterviewEngine` | 主流程编排器，协调面试启动、回答提交、报告生成 |
| `InterviewStateMachine` | 基于评分启发式规则决定每轮后进入 `FOLLOW_UP` / `NEXT_TOPIC` / `REPORTING` |
| `QuestionSelector` | 根据面试计划、历史轮次和状态机决策选择下一题主题 |
| `SubmissionPersistenceService` | 处理幂等回答提交，使用 `SELECT ... FOR UPDATE` 防并发 |
| `ReportAggregator` | 聚合所有轮次评估为最终报告，包含技能诊断 |
| `RiskClassifier` | 基于覆盖度、得分和风险标签将技能分类到诊断等级 |
| `SkillCoverageCalculator` | 计算覆盖率: intersection(已覆盖, 必需) / 必需 |
| `AssessmentScoreCalculator` | 加权平均分: correctness(40%) + depth(30%) + projectEvidence(20%) + communication(10%) |
| `MockModelProvider` | `@Primary` 的 `ModelProvider` 模拟实现，V0.1 用于模拟 LLM 响应 |

### 幂等性设计

`submitAnswer` 使用 `clientRequestId` + `sessionId` 作为幂等键：
- `RequestIdempotencyEntity` 跟踪状态: `PROCESSING` → `SUCCEEDED` / `FAILED`
- 内容哈希 (`SHA-256`) 确保相同 `clientRequestId` 不能提交不同答案
- 对幂等记录和会话记录使用 `SELECT ... FOR UPDATE` 防止并发竞争
- `CONTENT_SAFETY_REJECTED` 失败后必须使用新的 `clientRequestId`

### 持久层

`infrastructure.persistence` 下的 JPA 实体：
- `InterviewSessionEntity` — 会话生命周期
- `InterviewPlanEntity` — 计划 JSON 数据 (`plan_json`)
- `QuestionTurnEntity` — 单个问题/回答/评估轮次
- `TurnAssessmentEntity` — 每轮评分结果
- `SkillAssessmentEntity` — 每项技能的聚合结果（报告生成时写入）
- `InterviewReportEntity` — 最终报告及 JSON 详情
- `RequestIdempotencyEntity` — 幂等性跟踪

所有 JSON 列通过 `ObjectMapper` 在 Service 层序列化/反序列化。

### 数据库结构

Flyway 迁移脚本: `V1__init_interview_schema.sql`
- MySQL 5.7，`utf8mb4_unicode_ci`
- 核心表: `interview_session`、`interview_plan`、`question_turn`、`turn_assessment`、`skill_assessment`、`interview_report`、`request_idempotency`
- `model_invocation` 表为 V0.2+ 预留（真实模型集成）

### 状态机规则

`InterviewStateMachine.decide()` 在以下情况返回 `REPORTING`：
- 已完成 10 轮，或
- 同一主题已问 3 题以上，或
- 连续 2 次以上低分（correctness ≤ 2），或
- 连续 2 次以上无效回答，或
- 所有核心主题已覆盖且当前主题已问 ≥1 题

否则根据模型建议和覆盖情况返回 `FOLLOW_UP`（同一主题追问）或 `NEXT_TOPIC`（切换主题）。

### 测试

- 集成测试使用 `@SpringBootTest` 配合 `test` profile（H2 内存数据库）
- `InterviewEngineIntegrationTest` — 完整 10 轮流程 + 幂等性 + 计划持久化
- 单元测试覆盖: `QuestionSelector`、`InterviewStateMachine`、`RiskClassifier`、`SkillCoverageCalculator`、`AssessmentScoreCalculator`
- 断言使用 AssertJ

## 代码风格

详见 `AGENT.md` 中的 Java / Spring Boot 编码规范（命名、异常处理、日志、Stream 使用等）。核心要点：
- 业务方法 ≤ 50 行，私有辅助方法 ≤ 30 行
- 复杂逻辑/有副作用的场景优先使用 `for` 循环而非 Stream
- `Optional` 仅用于返回值，禁止用于字段或参数
- 禁止用 `Map<String, Object>` 代替 DTO — 必须定义显式类型
- Service 方法结构: `validate` → `buildContext` → `process` → `buildResponse`
