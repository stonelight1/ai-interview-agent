# AI Java 面试 Agent - V0.1 工程补丁规格

> 本文档用于补充上一版 `ai_interview_agent_v01_engine_spec.md`。
> 目标：修正 Codex 反馈中指出的状态、评分、状态机决策、并发幂等、数据库约束、API 暴露、异常策略、ModelProvider 设计问题。
> 本文档优先级高于上一版文档中冲突的内容。

---

## 1. 技术选型固定

V0.1 采用：

```text
Java 21
Spring Boot 3.x
Maven 单模块工程
Spring Data JPA
MySQL 8
Flyway
Bean Validation
JUnit 5
MockModelProvider
```

暂不使用：

```text
Redis
MQ
WebSocket
状态机框架
微服务
Spring Security
支付系统
文件上传
流式输出
```

第一阶段只做后端和自动化测试。

---

## 2. 状态机修正

### 2.1 InterviewStatus 增加 REPORTING

```java
enum InterviewStatus {
    CREATED,      // 已创建 session，尚未生成计划
    PLANNED,      // 已生成面试计划，但未开始答题
    IN_PROGRESS,  // 面试答题中
    REPORTING,    // 答题已结束，正在或等待生成报告
    FINISHED,     // 报告已成功生成
    FAILED        // 流程失败，不可继续
}
```

### 2.2 状态含义

不要把 `FINISHED` 当作“答题结束”。

正确含义：

```text
答题结束
↓
REPORTING
↓
报告生成成功
↓
FINISHED
```

如果报告生成失败：

```text
REPORTING
↓
仍保持 REPORTING
↓
允许用户或系统重试生成报告
```

只有出现不可恢复的流程错误时才进入：

```text
FAILED
```

---

## 3. 状态流转规则

### 3.1 创建面试

```text
POST /api/interviews
↓
CREATED
↓
解析简历 + 解析 JD + 生成面试计划 + 生成第一题
↓
PLANNED / IN_PROGRESS
```

实际实现中，为了减少一次接口调用，可以创建后直接生成第一题，并将状态置为：

```text
IN_PROGRESS
```

### 3.2 提交回答

```text
IN_PROGRESS
↓
用户提交回答
↓
保存 answer
↓
模型评分
↓
Java 规则计算最终决策
↓
生成下一题 或 进入 REPORTING
```

### 3.3 报告生成

```text
REPORTING
↓
聚合评分数据
↓
模型润色报告
↓
保存 report
↓
FINISHED
```

### 3.4 禁止状态

以下状态不允许提交回答：

```text
CREATED
PLANNED
REPORTING
FINISHED
FAILED
```

如果用户在这些状态提交回答，返回业务错误。

---

## 4. 模型不能直接控制状态机

模型输出的 `decision` 只能作为建议字段：

```java
enum ModelDecisionSuggestion {
    FOLLOW_UP,
    NEXT_TOPIC,
    END
}
```

系统最终决策由 Java 规则统一计算：

```java
enum FinalInterviewDecision {
    FOLLOW_UP,
    NEXT_TOPIC,
    REPORTING
}
```

### 4.1 决策输入

Java 状态机计算最终决策时使用：

- 当前轮次
- 最大轮次
- 当前主题连续追问次数
- 当前主题是否核心主题
- 当前主题历史分数
- 所有主题覆盖情况
- 模型建议 decision
- 当前回答有效性
- 当前回答评分

### 4.2 决策优先级

从高到低：

#### 规则 1：达到最大轮次

```text
currentTurn >= maxTurns
→ REPORTING
```

#### 规则 2：所有核心主题已经覆盖，且当前轮次不少于 6

```text
allCoreTopicsCovered == true && currentTurn >= 6 && modelSuggest == END
→ REPORTING
```

#### 规则 3：当前主题连续追问次数达到上限

```text
currentTopicFollowUpCount >= 3
→ NEXT_TOPIC
```

#### 规则 4：当前主题连续低分

低分定义：

```text
correctness <= 2
```

如果当前主题连续 2 次低分：

```text
→ NEXT_TOPIC
```

#### 规则 5：回答无效

无效回答定义：

```text
answer == null
或者 trim 后长度 < 10
或者明显与问题无关
```

第一次无效：

```text
FOLLOW_UP
```

第二次无效：

```text
NEXT_TOPIC
```

#### 规则 6：模型建议 END 但未覆盖核心主题

```text
modelSuggest == END && coreTopicsNotCovered
→ NEXT_TOPIC
```

#### 规则 7：模型建议 FOLLOW_UP 且未触发上限

```text
modelSuggest == FOLLOW_UP
→ FOLLOW_UP
```

#### 规则 8：默认

```text
NEXT_TOPIC
```

---

## 5. 评分算法定义

评分维度：

```text
correctness      知识正确性
depth            回答深度
projectEvidence  项目证据
communication    表达清晰度
```

每项 1～5 分。

### 5.1 单轮总分公式

```text
turnScore =
correctness      * 0.40
+ depth          * 0.30
+ projectEvidence * 0.20
+ communication  * 0.10
```

Java 实现建议：

```java
BigDecimal turnScore =
    correctness * 0.40
  + depth * 0.30
  + projectEvidence * 0.20
  + communication * 0.10;
```

四舍五入保留 2 位。

### 5.2 为什么这样加权

原因：

- 技术面试首先看回答是否正确，所以 correctness 权重最高。
- 3～10 年 Java 开发不能只会背概念，所以 depth 第二。
- 对有经验候选人，项目证据很关键，所以 projectEvidence 第三。
- communication 重要，但不能盖过技术能力。

---

## 6. 技能分聚合算法

### 6.1 skillTags 来源

每轮评分会返回：

```json
{
  "skillTags": ["Redis", "AOF", "Persistence"]
}
```

系统将该轮 `turnScore` 归入这些 skillTag。

### 6.2 技能平均分

某技能得分：

```text
skillScore = 该 skillTag 关联的所有 turnScore 平均值
```

示例：

```text
Redis 出现 3 轮
分数分别为 3.2, 2.8, 3.6
Redis skillScore = 3.2
```

### 6.3 技能等级

```text
4.5～5.0    EXCELLENT
3.8～4.49   GOOD
3.0～3.79   PASS
2.0～2.99   WEAK
1.0～1.99   RISK
```

### 6.4 没有被问到的技能

如果某技能来自 JD requiredSkills，但未在本次面试中被覆盖：

```text
level = NOT_COVERED
score = null
```

---

## 7. 技能覆盖率定义

技能覆盖率不能让模型自由判断。

### 7.1 分母

分母使用：

```text
JD requiredSkills
+
面试计划中的核心主题 skillTags
```

去重后得到 `requiredSkillSet`。

示例：

```text
JD requiredSkills = [Java, Redis, MySQL, SpringBoot]
Plan core skillTags = [Redis, MQ, ProjectExperience]
requiredSkillSet = [Java, Redis, MySQL, SpringBoot, MQ, ProjectExperience]
分母 = 6
```

### 7.2 分子

分子使用本次面试中至少被问过 1 次的技能：

```text
coveredSkillSet
```

### 7.3 公式

```text
skillCoverage = coveredSkillSet.size / requiredSkillSet.size * 100
```

四舍五入为整数。

### 7.4 注意

技能覆盖率只表示“问到了多少关键技能”，不代表掌握程度。

掌握程度看 skillScore。

---

## 8. 风险判定规则

风险不是模型自由写，而是根据评分和 riskTags 聚合。

### 8.1 高风险 High Risk

满足任一条件：

```text
skillScore < 2.0
或者
同一 riskTag 出现次数 >= 2 且相关轮次 correctness <= 2
或者
JD requiredSkill 完全未覆盖且该技能是核心要求
```

示例：

```text
Redis AOF 连续答错
K8S 是 JD 必备但简历和回答均无证据
```

### 8.2 中风险 Medium Risk

满足任一条件：

```text
2.0 <= skillScore < 3.0
或者
同一 riskTag 出现 1 次
或者
projectEvidence 平均分 < 3
```

### 8.3 低风险 Low Risk

满足任一条件：

```text
3.0 <= skillScore < 3.8
或者
回答正确但深度不足
或者
有项目经验但表达不清
```

### 8.4 优势 Strength

满足：

```text
skillScore >= 4.0
且
至少出现 2 轮相关问题
且
projectEvidence 平均分 >= 3.5
```

---

## 9. 岗位匹配等级

岗位匹配等级由应用层计算。

### 9.1 输入指标

```text
avgTurnScore        所有轮次平均分
skillCoverage       技能覆盖率
highRiskCount       高风险数量
mediumRiskCount     中风险数量
requiredSkillMissCount 必备技能未覆盖数量
```

### 9.2 规则

#### HIGH

```text
avgTurnScore >= 4.0
skillCoverage >= 80
highRiskCount == 0
requiredSkillMissCount == 0
```

#### MEDIUM_HIGH

```text
avgTurnScore >= 3.5
skillCoverage >= 70
highRiskCount <= 1
```

#### MEDIUM

```text
avgTurnScore >= 3.0
skillCoverage >= 60
highRiskCount <= 2
```

#### LOW

```text
其他情况
```

---

## 10. 回答质量等级

### 10.1 平均分

```text
avgTurnScore = 所有 turnScore 平均值
```

### 10.2 等级

```text
4.5～5.0    优秀
3.8～4.49   良好
3.0～3.79   合格
2.0～2.99   较弱
1.0～1.99   高风险
```

---

## 11. 结论置信度

结论置信度不是模型生成。

### 11.1 输入

```text
answeredTurnCount
skillCoverage
validAnswerRatio
modelFailureCount
```

### 11.2 validAnswerRatio

有效回答定义：

```text
answer trim 后长度 >= 10
且
模型未判定为明显无关
```

```text
validAnswerRatio = validAnswerCount / answeredTurnCount
```

### 11.3 规则

#### HIGH

```text
answeredTurnCount >= 10
skillCoverage >= 75
validAnswerRatio >= 0.8
modelFailureCount == 0
```

#### MEDIUM

```text
answeredTurnCount >= 6
skillCoverage >= 50
validAnswerRatio >= 0.6
modelFailureCount <= 1
```

#### LOW

```text
其他情况
```

---

## 12. 并发与幂等规则

### 12.1 问题

用户可能：

- 双击提交
- 网络重试
- 浏览器重复发送
- 同一轮提交两次不同答案

必须防止产生两个相同 turnNo。

### 12.2 数据库唯一约束

`question_turn` 增加：

```sql
UNIQUE KEY uk_question_turn_session_turn (session_id, turn_no)
```

`interview_report` 增加：

```sql
UNIQUE KEY uk_interview_report_session (session_id)
```

### 12.3 Session 乐观锁

`interview_session` 增加：

```sql
version BIGINT NOT NULL DEFAULT 0
```

JPA 实体使用：

```java
@Version
private Long version;
```

提交回答时必须基于 session 当前状态更新。

### 12.4 幂等 Key

提交回答接口增加：

```json
{
  "answer": "...",
  "clientRequestId": "uuid"
}
```

新增表：

```sql
CREATE TABLE request_idempotency (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  session_id VARCHAR(64) NOT NULL,
  client_request_id VARCHAR(128) NOT NULL,
  request_type VARCHAR(64) NOT NULL,
  response_json JSON NULL,
  created_at DATETIME NOT NULL,
  UNIQUE KEY uk_idempotency_session_request (session_id, client_request_id, request_type)
);
```

### 12.5 幂等处理逻辑

```text
收到请求
↓
查询 session_id + clientRequestId + requestType 是否存在
↓
如果存在且已有 response_json
    直接返回之前结果
如果不存在
    创建幂等记录
    执行业务
    保存 response_json
    返回结果
```

### 12.6 同一轮重复提交

如果当前轮已经有 answer：

- 如果 clientRequestId 相同，返回之前结果。
- 如果 clientRequestId 不同，返回错误：

```text
当前问题已经回答，请不要重复提交。
```

---

## 13. 数据库约束补充

### 13.1 interview_session

```sql
ALTER TABLE interview_session
  ADD COLUMN version BIGINT NOT NULL DEFAULT 0,
  ADD COLUMN updated_at DATETIME NOT NULL,
  ADD INDEX idx_interview_session_status (status);
```

### 13.2 interview_plan

```sql
ALTER TABLE interview_plan
  ADD UNIQUE KEY uk_interview_plan_session (session_id),
  ADD INDEX idx_interview_plan_session (session_id);
```

### 13.3 question_turn

```sql
ALTER TABLE question_turn
  ADD UNIQUE KEY uk_question_turn_session_turn (session_id, turn_no),
  ADD INDEX idx_question_turn_session (session_id),
  ADD COLUMN updated_at DATETIME NOT NULL;
```

### 13.4 turn_assessment

```sql
ALTER TABLE turn_assessment
  ADD UNIQUE KEY uk_turn_assessment_question_turn (question_turn_id),
  ADD INDEX idx_turn_assessment_question_turn (question_turn_id),
  ADD CONSTRAINT chk_correctness CHECK (correctness BETWEEN 1 AND 5),
  ADD CONSTRAINT chk_depth CHECK (depth BETWEEN 1 AND 5),
  ADD CONSTRAINT chk_project_evidence CHECK (project_evidence BETWEEN 1 AND 5),
  ADD CONSTRAINT chk_communication CHECK (communication BETWEEN 1 AND 5),
  ADD COLUMN turn_score DECIMAL(4,2) NOT NULL,
  ADD COLUMN final_decision VARCHAR(32) NOT NULL,
  ADD COLUMN updated_at DATETIME NOT NULL;
```

### 13.5 skill_assessment

```sql
ALTER TABLE skill_assessment
  ADD UNIQUE KEY uk_skill_assessment_session_skill (session_id, skill_name),
  ADD INDEX idx_skill_assessment_session (session_id),
  ADD COLUMN updated_at DATETIME NOT NULL;
```

### 13.6 interview_report

```sql
ALTER TABLE interview_report
  ADD UNIQUE KEY uk_interview_report_session (session_id),
  ADD INDEX idx_interview_report_session (session_id),
  ADD COLUMN updated_at DATETIME NOT NULL;
```

### 13.7 外键策略

V0.1 可以不强制使用数据库外键，避免开发期调整复杂。

但必须保证逻辑关联：

- 所有表用 session_id 关联 session
- turn_assessment 用 question_turn_id 关联 question_turn
- Repository 层查询必须带 session_id 校验归属，避免越权读取

后续稳定后可补充物理外键。

---

## 14. API 返回内容修正

### 14.1 提交回答时不要返回完整评分

面试过程中不应该把完整 assessment、riskTags、skillTags 返回给前端。

原因：

- 用户会根据评分调整后续回答
- 风险标签会泄露系统判断
- 影响面试真实性

### 14.2 提交回答响应

```http
POST /api/interviews/{sessionId}/turns
```

请求：

```json
{
  "answer": "...",
  "clientRequestId": "uuid"
}
```

响应：

如果继续面试：

```json
{
  "sessionId": "xxx",
  "turnNo": 2,
  "status": "IN_PROGRESS",
  "nextQuestion": {
    "question": "AOF rewrite 期间的新写命令如何处理？",
    "topic": "Redis"
  },
  "finished": false
}
```

如果答题结束，进入报告阶段：

```json
{
  "sessionId": "xxx",
  "status": "REPORTING",
  "finished": true,
  "message": "面试已结束，可以生成报告。"
}
```

### 14.3 报告阶段才展示评分

报告接口可以返回：

- 技能评分
- 风险项
- 每轮简评
- 总体建议

---

## 15. 异常策略细化

### 15.1 模型超时

场景：

```text
调用模型超过 timeout
```

策略：

```text
重试 1 次
仍失败：记录 model_invocation failure
如果发生在评分阶段：本轮保持未评分状态，允许用户重试提交
如果发生在报告阶段：session 保持 REPORTING，允许重试报告
```

### 15.2 JSON 格式错误

场景：

```text
模型返回非 JSON 或字段缺失
```

策略：

```text
尝试 JSON repair 1 次
失败后重新请求模型 1 次
仍失败：记录失败
评分阶段：返回“面试官分析失败，请重试”
报告阶段：保持 REPORTING
```

不要直接切换主题。

### 15.3 内容安全拒绝

场景：

```text
模型拒绝处理内容
```

策略：

```text
如果是简历/JD解析阶段：创建失败，提示用户修改输入
如果是回答评分阶段：标记本轮无效回答，允许用户重新回答一次
如果多次触发：结束面试进入 REPORTING，报告中标记置信度 LOW
```

### 15.4 数据库失败

场景：

```text
保存 answer / assessment / report 失败
```

策略：

```text
事务回滚
session 保持原状态
不推进 turnNo
返回系统错误
允许用户重试
```

### 15.5 报告生成失败

策略：

```text
session 保持 REPORTING
不写入半成品 report
允许调用 POST /api/interviews/{sessionId}/report/retry
```

---

## 16. 事务边界

### 16.1 创建面试事务

创建面试包含：

- 保存 session
- 保存 plan
- 保存 first question_turn

建议一个事务。

如果模型调用放在事务内可能导致长事务。

推荐：

```text
先调用模型生成结构化数据
↓
模型成功后
↓
开启事务写入数据库
```

### 16.2 提交回答事务

建议拆成两段：

第一段事务：

```text
校验 session
校验 current turn
保存 answer
```

模型调用：

```text
事务外调用模型评分
```

第二段事务：

```text
保存 assessment
根据 Java 规则计算 finalDecision
生成下一题或置为 REPORTING
更新 session
保存幂等 response
```

注意：

- 使用乐观锁防止并发覆盖。
- 如果第二段失败，不应推进状态。

---

## 17. ModelProvider 简化

V0.1 不做流式输出。

接口改为：

```java
public interface ModelProvider {

    <T> T generateJson(ModelRequest request, Class<T> responseType);

    String generateText(ModelRequest request);

}
```

### 17.1 ModelRequest

```java
public class ModelRequest {
    private String purpose;
    private String systemPrompt;
    private String userPrompt;
    private Map<String, Object> variables;
    private Integer timeoutSeconds;
    private String sessionId;
}
```

### 17.2 后续再扩展

以下后置：

```java
stream()
capability()
json mode 自动适配
多模型路由
降级模型
```

V0.1 先不实现，避免接口设计空转。

---

## 18. MockModelProvider 要求

先使用 MockModelProvider 跑通状态机。

### 18.1 Mock 能力

MockModelProvider 需要根据 purpose 返回固定结构。

purpose 包括：

```text
PARSE_RESUME
PARSE_JD
GENERATE_PLAN
GENERATE_FIRST_QUESTION
ASSESS_ANSWER
POLISH_REPORT
```

### 18.2 Mock 回答策略

`ASSESS_ANSWER` 可以根据 answer 内容简单判断：

```text
answer 包含 “不知道” → 低分
answer 长度 < 10 → 无效/低分
answer 包含 Redis / MySQL / 项目 → 中等分
answer 包含 原理 / 场景 / 优化 / 踩坑 → 高分
```

这样可以先测试状态机：

- 低分切换主题
- 高分继续追问
- 达到 10 轮结束
- 报告聚合

---

## 19. API 补充

### 19.1 重试生成报告

```http
POST /api/interviews/{sessionId}/report/retry
```

只允许状态：

```text
REPORTING
```

响应：

```json
{
  "sessionId": "xxx",
  "status": "FINISHED",
  "report": {}
}
```

### 19.2 获取内部调试数据

开发阶段可以提供：

```http
GET /api/interviews/{sessionId}/debug
```

返回完整 assessment。

但只允许 dev profile。

生产环境禁止。

---

## 20. Bean Validation

### 20.1 创建面试请求

```java
class CreateInterviewRequest {

    @NotBlank
    @Size(min = 100, max = 20000)
    private String resumeText;

    @NotBlank
    @Size(min = 50, max = 10000)
    private String jdText;
}
```

### 20.2 提交回答请求

```java
class SubmitAnswerRequest {

    @NotBlank
    @Size(min = 1, max = 10000)
    private String answer;

    @NotBlank
    @Size(max = 128)
    private String clientRequestId;
}
```

---

## 21. 单元测试补充

必须覆盖以下测试：

### 21.1 状态测试

- 创建面试后状态为 IN_PROGRESS
- 达到最大轮次后进入 REPORTING
- 报告生成成功后进入 FINISHED
- REPORTING 状态不能继续提交回答
- FINISHED 状态不能继续提交回答

### 21.2 决策测试

- 模型建议 END 但核心主题未覆盖，系统改为 NEXT_TOPIC
- 当前主题连续追问 3 次，系统强制 NEXT_TOPIC
- 连续两次低分，系统强制 NEXT_TOPIC
- 第 10 轮强制 REPORTING
- 第一次无效回答 FOLLOW_UP，第二次 NEXT_TOPIC

### 21.3 幂等测试

- 同一个 clientRequestId 重复提交，返回相同结果
- 不同 clientRequestId 重复提交同一轮，返回错误
- 并发提交不会产生两个相同 turnNo
- question_turn(session_id, turn_no) 唯一约束生效

### 21.4 报告测试

- REPORTING 状态可以生成报告
- 报告生成失败保持 REPORTING
- 报告生成成功状态变为 FINISHED
- 同一 session 只能有一份 report

### 21.5 评分聚合测试

- turnScore 按权重正确计算
- skillScore 按 skillTags 聚合
- skillCoverage 分母使用 requiredSkillSet
- 高/中/低风险阈值正确
- confidenceLevel 正确计算

---

## 22. Flyway 脚本建议

首个脚本：

```text
V1__init_interview_schema.sql
```

包含：

- interview_session
- interview_plan
- question_turn
- turn_assessment
- skill_assessment
- interview_report
- model_invocation
- request_idempotency

后续不要使用 Hibernate 自动建表作为主要方案。

开发期也建议：

```properties
spring.jpa.hibernate.ddl-auto=validate
```

---

## 23. 实现顺序更新

Codex 接下来请按以下顺序实现：

### Step 1：创建 Spring Boot 3 + Java 21 Maven 项目

包含：

- web
- validation
- data-jpa
- mysql driver
- flyway
- lombok 可选
- test

### Step 2：编写 Flyway 初始化脚本

先把表和约束建好。

### Step 3：实现领域枚举和实体

重点：

- InterviewStatus 包含 REPORTING
- InterviewSession 包含 @Version
- TurnAssessment 包含 modelSuggestion 和 finalDecision
- turnScore 持久化

### Step 4：实现 MockModelProvider

不要接真实模型。

### Step 5：实现评分算法服务

```java
AssessmentScoreCalculator
SkillAssessmentAggregator
RiskClassifier
ConfidenceCalculator
MatchLevelCalculator
```

### Step 6：实现 InterviewStateMachine

模型 suggestion 只是输入，最终输出由 Java 规则决定。

### Step 7：实现 InterviewEngine

提供：

```java
StartInterviewResult startInterview(String resumeText, String jdText);

SubmitAnswerResult submitAnswer(String sessionId, String answer, String clientRequestId);

InterviewReportResult generateReport(String sessionId);
```

### Step 8：实现 REST Controller

注意过程接口不要返回完整评分。

### Step 9：写单元测试

先保证业务规则可靠，再做前端。

---

## 24. V0.1 更新后的验收标准

1. 使用 MockModelProvider 可以完整跑通一次 10 轮面试。
2. 面试结束后状态进入 REPORTING，而不是 FINISHED。
3. 报告生成成功后才进入 FINISHED。
4. 模型 decision 只作为 suggestion，Java 状态机产生 finalDecision。
5. 每轮 turnScore 按固定权重计算。
6. skillScore、skillCoverage、risk、matchLevel、confidence 都由应用层算法生成。
7. 提交回答支持 clientRequestId 幂等。
8. 同一 session 同一 turnNo 不会重复生成。
9. 报告接口可以单独重试。
10. 面试过程中接口不返回完整评分和风险标签。
11. 数据库有必要的唯一约束、索引、CHECK、updated_at、version。
12. 失败场景不会错误推进 session 状态。
13. 所有关键规则有单元测试。

---

## 25. 当前阶段最高优先级

请不要急着接真实 DeepSeek。

请不要急着做页面。

请不要急着做上传。

请先完成：

```text
评分算法
+
状态机决策
+
幂等提交
+
报告聚合
+
Mock 全流程测试
```

原因：

如果这部分做扎实，这个项目就不是 AI 套壳，而是一个可控、可评测、可迭代的 Java 面试决策引擎。
