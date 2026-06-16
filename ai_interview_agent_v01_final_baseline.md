# AI Java 面试 Agent - V0.1 最终工程基线文档

> 本文档是 `ai_interview_agent_v01_engine_spec.md` 与 `ai_interview_agent_v01_engine_patch.md` 的合并修正版。
> 目标：作为 V0.1 唯一编码依据。
>
> 本文档已经吸收以下关键修正：
>
> - 增加 REPORTING 状态
> - 固定 10 轮面试，不做提前结束
> - 明确 turn_no 与 answered_turn_count 语义
> - 模型 decision 只作为建议，最终状态由 Java 规则决定
> - 增加 question_turn 状态，避免保存答案后模型失败导致卡死
> - 增强 request_idempotency 幂等状态
> - 增加标准化 skill_id
> - 区分 HIGH_RISK 与 EVIDENCE_MISSING
> - 明确评分、风险、匹配等级、置信度算法
> - 给出最终 Flyway V1 建表脚本
> - 第一阶段只做后端 + Mock 模型 + 自动化测试

---

# 1. 项目定位

## 1.1 产品名称

暂定：

```text
AI Java 技术面试官
```

## 1.2 目标用户

V0.1 只服务：

```text
3～10 年 Java 后端开发者
```

典型用户：

- 被裁员后准备重新面试的 Java 程序员
- 想跳槽涨薪的 Java 后端开发
- 面试前想查漏补缺的开发者
- 简历中包含 Java / Spring Boot / Redis / MySQL / MQ / 微服务经验的人

## 1.3 不服务范围

V0.1 暂不服务：

- 应届生
- 前端
- 测试
- 产品经理
- 算法工程师
- 运维
- 架构师高端面试
- 非技术岗

---

# 2. V0.1 MVP 范围

## 2.1 必做

用户输入：

```text
简历文本
+
JD 文本
```

系统流程：

```text
解析简历
↓
解析 JD
↓
生成面试计划
↓
固定进行 10 轮文字面试
↓
每轮回答后结构化评分
↓
Java 状态机决定下一题主题和追问
↓
第 10 轮评分完成后进入 REPORTING
↓
生成最终能力诊断报告
↓
FINISHED
```

## 2.2 不做

V0.1 不做：

- 登录注册
- PDF / Word 上传
- OCR
- 支付
- 会员
- 小程序
- App
- EXE
- 语音面试
- AI 音色
- 公司题库
- 通过率预测
- 薪资预测
- 多模型复杂路由
- Redis
- MQ
- WebSocket
- 微服务
- Spring Security
- 前端页面

第一阶段只做：

```text
后端
+
MockModelProvider
+
REST API
+
数据库
+
自动化测试
```

---

# 3. 技术选型

固定使用：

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

JPA 配置建议：

```properties
spring.jpa.hibernate.ddl-auto=validate
```

数据库结构由 Flyway 管理。

---

# 4. 核心价值

不要做成 DeepSeek / ChatGPT 套壳。

用户自己可以对 DeepSeek 说：

```text
请根据我的简历和 JD 模拟面试我。
```

所以本产品的核心价值必须是：

- 可控的面试流程
- 固定轮次
- 动态追问
- 状态机决策
- 结构化评分
- 技能聚合
- 风险诊断
- 能力变化记录
- 可回归测试的 Java 面试决策引擎

真正资产不是页面，而是：

```text
Java 面试状态机
+
评分算法
+
技能标签体系
+
追问决策规则
+
报告聚合逻辑
```

---

# 5. 轮次语义

必须统一以下概念，避免差一轮错误。

## 5.1 turn_no

```text
question_turn.turn_no = 问题编号
```

范围：

```text
1～10
```

第一题：

```text
turn_no = 1
```

第十题：

```text
turn_no = 10
```

## 5.2 answered_turn_count

```text
answered_turn_count = 已完成评分的回答数
```

只有当某一轮满足：

```text
question_turn.status = ASSESSED
且
turn_assessment 已保存
```

才计入 answered_turn_count。

## 5.3 结束规则

V0.1 固定 10 轮。

不提前结束。

```text
answered_turn_count < 10
→ 继续生成下一题

answered_turn_count == 10
→ 进入 REPORTING
```

不做：

```text
第 6 轮后提前结束
```

原因：

- MVP 测试结果更稳定
- 不同用户可比较
- 回归测试更容易
- 状态机更简单

---

# 6. 状态定义

## 6.1 InterviewStatus

```java
public enum InterviewStatus {
    CREATED,      // 已创建 session，尚未完成计划
    IN_PROGRESS,  // 面试答题中
    REPORTING,    // 10轮答题已完成，等待或正在生成报告
    FINISHED,     // 报告已成功生成
    FAILED        // 不可恢复失败
}
```

V0.1 可以不使用 PLANNED 状态。

创建面试成功后直接生成第一题并进入：

```text
IN_PROGRESS
```

## 6.2 QuestionTurnStatus

```java
public enum QuestionTurnStatus {
    WAITING_ANSWER, // 问题已生成，等待用户回答
    ASSESSING,      // 用户答案已保存，正在或等待评分
    ASSESSED        // 评分完成
}
```

## 6.3 IdempotencyStatus

```java
public enum IdempotencyStatus {
    PROCESSING,
    SUCCEEDED,
    FAILED
}
```

---

# 7. 状态流转

## 7.1 创建面试

```text
POST /api/interviews
↓
解析简历
↓
解析 JD
↓
生成面试计划
↓
生成 turn_no = 1 的第一题
↓
保存 session / plan / question_turn
↓
状态 IN_PROGRESS
```

## 7.2 提交回答

```text
POST /api/interviews/{sessionId}/turns
↓
校验幂等
↓
找到当前 WAITING_ANSWER 或 ASSESSING 的 question_turn
↓
如果 WAITING_ANSWER：
    保存 answer
    question_turn.status = ASSESSING
↓
调用模型评分
↓
保存 turn_assessment
↓
question_turn.status = ASSESSED
↓
answered_turn_count + 1
↓
如果 answered_turn_count == 10：
    session.status = REPORTING
否则：
    Java 状态机选择下一题主题
    生成下一题 question_turn(turn_no + 1)
↓
保存幂等响应
```

## 7.3 评分失败后的恢复

如果用户答案已经保存，但模型评分失败：

```text
question_turn.status = ASSESSING
session.status = IN_PROGRESS
```

同一个 clientRequestId 重试时：

```text
不重新保存答案
继续对同一个 question_turn 执行评分
```

不同 clientRequestId 提交同一轮时：

```text
如果 question_turn.status = ASSESSING
返回：当前回答正在评分，请稍后重试。
```

## 7.4 报告生成

```text
POST /api/interviews/{sessionId}/report
或
POST /api/interviews/{sessionId}/report/retry
↓
要求 session.status = REPORTING
↓
应用层聚合评分
↓
模型润色报告
↓
保存 interview_report
↓
session.status = FINISHED
```

报告生成失败：

```text
session.status 保持 REPORTING
允许重试
```

---

# 8. 模型不能直接控制状态机

模型输出 decision 只是建议。

```java
public enum ModelDecisionSuggestion {
    FOLLOW_UP,
    NEXT_TOPIC,
    END
}
```

Java 领域服务输出最终决策。

```java
public enum FinalInterviewDecision {
    FOLLOW_UP,
    NEXT_TOPIC,
    REPORTING
}
```

V0.1 固定 10 轮，所以：

```text
模型建议 END
```

不能直接结束面试。

---

# 9. Java 状态机决策规则

## 9.1 决策输入

```text
answered_turn_count
max_turns
当前主题连续追问次数
当前主题历史分数
所有核心主题覆盖情况
模型建议 decision
当前回答有效性
当前回答评分
```

## 9.2 决策优先级

从高到低。

### 规则 1：达到 10 轮

```text
answered_turn_count >= 10
→ REPORTING
```

### 规则 2：当前主题连续追问达到上限

```text
currentTopicFollowUpCount >= 3
→ NEXT_TOPIC
```

### 规则 3：当前主题连续两次低分

低分定义：

```text
correctness <= 2
```

如果当前主题连续 2 次低分：

```text
→ NEXT_TOPIC
```

### 规则 4：回答无效

无效回答定义：

```text
answer == null
或者 trim 后长度 < 10
或者模型判定明显无关
```

第一次无效：

```text
FOLLOW_UP
```

第二次无效：

```text
NEXT_TOPIC
```

### 规则 5：核心主题尚未覆盖

如果存在未覆盖核心主题，并且当前主题已经问过至少 1 轮：

```text
优先 NEXT_TOPIC 到未覆盖核心主题
```

### 规则 6：模型建议 FOLLOW_UP 且未触发上限

```text
FOLLOW_UP
```

### 规则 7：默认

```text
NEXT_TOPIC
```

---

# 10. 技能标签标准化

模型不能自由生成技能标签作为聚合依据。

必须建立标准化 skill_id。

## 10.1 SkillId 枚举

V0.1 首批支持：

```java
public enum SkillId {
    JAVA,
    JVM,
    CONCURRENCY,
    SPRING,
    SPRING_BOOT,
    SPRING_CLOUD,
    MYSQL,
    MYSQL_INDEX,
    MYSQL_TRANSACTION,
    REDIS,
    REDIS_AOF,
    REDIS_RDB,
    REDIS_CACHE_PROBLEMS,
    REDIS_DISTRIBUTED_LOCK,
    RABBITMQ,
    ROCKETMQ,
    KAFKA,
    MICROSERVICE,
    DISTRIBUTED_SYSTEM,
    DOCKER,
    KUBERNETES,
    PROJECT_EXPERIENCE,
    SYSTEM_DESIGN,
    PERFORMANCE_OPTIMIZATION,
    TROUBLESHOOTING,
    COMMUNICATION
}
```

## 10.2 标签映射

需要一个 `SkillNormalizer`。

示例：

```text
SpringBoot       → SPRING_BOOT
Spring Boot      → SPRING_BOOT
spring-boot      → SPRING_BOOT
Redis            → REDIS
AOF              → REDIS_AOF
RDB              → REDIS_RDB
缓存击穿          → REDIS_CACHE_PROBLEMS
分布式锁          → REDIS_DISTRIBUTED_LOCK
MySQL索引         → MYSQL_INDEX
事务             → MYSQL_TRANSACTION
K8S              → KUBERNETES
kubernetes       → KUBERNETES
```

## 10.3 模型输出要求

模型可以输出：

```json
{
  "skillTags": ["Redis", "AOF", "缓存持久化"]
}
```

但系统必须转换成：

```json
{
  "skillIds": ["REDIS", "REDIS_AOF"]
}
```

聚合、覆盖率、风险判断全部基于 `skill_id`。

---

# 11. 评分算法

## 11.1 评分维度

每轮回答评分：

```text
correctness       知识正确性
depth             回答深度
projectEvidence   项目证据
communication     表达清晰度
```

范围：

```text
1～5
```

## 11.2 单轮总分

```text
turnScore =
correctness * 0.40
+ depth * 0.30
+ projectEvidence * 0.20
+ communication * 0.10
```

保留两位小数。

## 11.3 低分定义

```text
correctness <= 2
```

## 11.4 有效回答定义

```text
answer trim 后长度 >= 10
且
模型未判定为明显无关
```

---

# 12. 技能分聚合

## 12.1 技能分来源

每轮评分会关联一个或多个标准化 `skill_id`。

该轮 `turnScore` 会归入对应技能。

## 12.2 技能平均分

```text
skillScore = 某 skill_id 关联的所有 turnScore 平均值
```

## 12.3 技能等级

```text
4.5～5.0     EXCELLENT
3.8～4.49    GOOD
3.0～3.79    PASS
2.0～2.99    WEAK
1.0～1.99    RISK
```

## 12.4 未覆盖技能

如果某 required skill 没被问到：

```text
diagnosis = EVIDENCE_MISSING
score = null
```

不能直接判定为 HIGH_RISK。

---

# 13. 技能覆盖率

## 13.1 分母 requiredSkillSet

来源：

```text
JD requiredSkills 标准化后
+
面试计划核心主题 skillIds
```

去重。

## 13.2 分子 coveredSkillSet

本次面试中至少被问过 1 次，并产生评分的 skill_id。

## 13.3 公式

```text
skillCoverage = coveredSkillSet.size / requiredSkillSet.size * 100
```

四舍五入为整数。

## 13.4 注意

技能覆盖率只代表：

```text
关键技能是否被问到
```

不代表：

```text
候选人掌握得好不好
```

掌握程度看 skillScore。

---

# 14. 诊断等级与风险分类

## 14.1 DiagnosisLevel

```java
public enum DiagnosisLevel {
    STRENGTH,
    LOW_RISK,
    MEDIUM_RISK,
    HIGH_RISK,
    EVIDENCE_MISSING
}
```

## 14.2 互斥优先级

同一技能最终只能进入一个诊断等级。

优先级：

```text
HIGH_RISK
>
MEDIUM_RISK
>
LOW_RISK
>
STRENGTH
>
EVIDENCE_MISSING
```

注意：

`EVIDENCE_MISSING` 不是能力风险，而是证据不足。

## 14.3 HIGH_RISK

满足任一条件：

```text
该技能已被问过，且 skillScore < 2.0
或者
该技能相关 riskTag 出现次数 >= 2 且相关轮次 correctness <= 2
```

不能因为“未覆盖”直接判 HIGH_RISK。

## 14.4 MEDIUM_RISK

满足任一条件：

```text
2.0 <= skillScore < 3.0
或者
该技能相关 riskTag 出现 1 次
或者
projectEvidence 平均分 < 3 且该技能需要项目经验支撑
```

## 14.5 LOW_RISK

满足任一条件：

```text
3.0 <= skillScore < 3.8
或者
回答正确但深度不足
或者
有项目经验但表达不清
```

## 14.6 STRENGTH

满足：

```text
skillScore >= 4.0
且
该技能至少出现 2 轮相关问题
且
projectEvidence 平均分 >= 3.5
```

## 14.7 EVIDENCE_MISSING

满足：

```text
requiredSkillSet 中存在该 skill_id
但 coveredSkillSet 中不存在该 skill_id
```

---

# 15. 岗位匹配等级

## 15.1 MatchLevel

```java
public enum MatchLevel {
    HIGH,
    MEDIUM_HIGH,
    MEDIUM,
    LOW
}
```

## 15.2 输入指标

```text
avgTurnScore
skillCoverage
highRiskCount
mediumRiskCount
evidenceMissingCount
requiredSkillMissCount
```

其中：

```text
requiredSkillMissCount = JD requiredSkills 中未覆盖技能数量
```

## 15.3 规则

### HIGH

```text
avgTurnScore >= 4.0
skillCoverage >= 80
highRiskCount == 0
requiredSkillMissCount == 0
evidenceMissingCount <= 1
```

### MEDIUM_HIGH

```text
avgTurnScore >= 3.5
skillCoverage >= 70
highRiskCount <= 1
evidenceMissingCount <= 2
```

### MEDIUM

```text
avgTurnScore >= 3.0
skillCoverage >= 60
highRiskCount <= 2
```

### LOW

其他情况。

---

# 16. 回答质量等级

```text
4.5～5.0     优秀
3.8～4.49    良好
3.0～3.79    合格
2.0～2.99    较弱
1.0～1.99    高风险
```

---

# 17. 结论置信度

## 17.1 ConfidenceLevel

```java
public enum ConfidenceLevel {
    HIGH,
    MEDIUM,
    LOW
}
```

## 17.2 输入指标

```text
answeredTurnCount
skillCoverage
validAnswerRatio
modelFailureCount
evidenceMissingCount
```

## 17.3 modelFailureCount 定义

```text
当前 session 中最终失败的模型任务数
```

不包括：

```text
第一次失败但重试后成功的调用
```

## 17.4 validAnswerRatio

```text
validAnswerRatio = validAnswerCount / answeredTurnCount
```

## 17.5 规则

### HIGH

```text
answeredTurnCount == 10
skillCoverage >= 75
validAnswerRatio >= 0.8
modelFailureCount == 0
evidenceMissingCount <= 1
```

### MEDIUM

```text
answeredTurnCount >= 6
skillCoverage >= 50
validAnswerRatio >= 0.6
modelFailureCount <= 1
```

### LOW

其他情况。

---

# 18. 幂等设计

## 18.1 请求字段

提交回答接口必须包含：

```json
{
  "answer": "...",
  "clientRequestId": "uuid"
}
```

## 18.2 request_hash

相同：

```text
session_id + client_request_id + request_type
```

如果请求内容不同，必须拒绝。

`request_hash` 计算建议：

```text
SHA-256(request_type + session_id + normalized_request_body)
```

## 18.3 幂等状态

```text
PROCESSING
SUCCEEDED
FAILED
```

## 18.4 幂等处理逻辑

```text
收到请求
↓
计算 request_hash
↓
查询 session_id + clientRequestId + requestType
↓
不存在：
    插入 PROCESSING
    执行业务
存在：
    如果 request_hash 不同：
        拒绝，返回 409
    如果 status = SUCCEEDED：
        返回 response_json
    如果 status = PROCESSING：
        检查业务状态
            如果 question_turn.status = ASSESSING：
                继续处理评分
            否则返回“请求处理中，请稍后重试”
    如果 status = FAILED：
        允许同 request_hash 重试
```

## 18.5 失败记录

失败时记录：

```text
status = FAILED
error_code
updated_at
```

可以根据错误类型决定是否允许重试。

---

# 19. 并发控制

## 19.1 Session 乐观锁

`interview_session` 使用：

```java
@Version
private Long version;
```

## 19.2 唯一约束

必须保证：

```text
question_turn(session_id, turn_no) 唯一
interview_report(session_id) 唯一
request_idempotency(session_id, client_request_id, request_type) 唯一
turn_assessment(question_turn_id) 唯一
```

## 19.3 重复提交

如果当前 `question_turn.status = ASSESSED`：

- 相同 clientRequestId：返回之前结果
- 不同 clientRequestId：返回错误

```text
当前问题已经回答，请勿重复提交。
```

如果当前 `question_turn.status = ASSESSING`：

- 相同 clientRequestId：继续处理或返回处理中
- 不同 clientRequestId：返回处理中

---

# 20. API 设计

## 20.1 创建面试

```http
POST /api/interviews
```

请求：

```json
{
  "resumeText": "...",
  "jdText": "..."
}
```

响应：

```json
{
  "sessionId": "xxx",
  "status": "IN_PROGRESS",
  "maxTurns": 10,
  "answeredTurnCount": 0,
  "planSummary": "本次面试重点考察 Redis、MySQL、项目经验和微服务。",
  "firstQuestion": {
    "turnNo": 1,
    "topic": "Redis",
    "question": "你在项目中 Redis 主要用来解决什么问题？能结合一个真实场景讲一下吗？"
  }
}
```

## 20.2 提交回答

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

继续面试响应：

```json
{
  "sessionId": "xxx",
  "status": "IN_PROGRESS",
  "answeredTurnCount": 1,
  "maxTurns": 10,
  "nextQuestion": {
    "turnNo": 2,
    "topic": "Redis",
    "question": "AOF rewrite 期间的新写命令如何处理？"
  },
  "finished": false
}
```

进入报告阶段响应：

```json
{
  "sessionId": "xxx",
  "status": "REPORTING",
  "answeredTurnCount": 10,
  "maxTurns": 10,
  "finished": true,
  "message": "面试已结束，可以生成报告。"
}
```

注意：

提交回答接口不返回：

- 完整 assessment
- riskTags
- skillTags
- turnScore
- 标准答案

评分信息只在报告阶段展示。

## 20.3 获取面试状态

```http
GET /api/interviews/{sessionId}
```

响应：

```json
{
  "sessionId": "xxx",
  "status": "IN_PROGRESS",
  "answeredTurnCount": 3,
  "maxTurns": 10,
  "currentQuestion": {
    "turnNo": 4,
    "topic": "MySQL",
    "question": "MySQL 索引失效有哪些常见场景？"
  }
}
```

## 20.4 生成报告

```http
POST /api/interviews/{sessionId}/report
```

只允许：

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

## 20.5 重试生成报告

```http
POST /api/interviews/{sessionId}/report/retry
```

只允许：

```text
REPORTING
```

## 20.6 获取报告

```http
GET /api/interviews/{sessionId}/report
```

只允许：

```text
FINISHED
```

---

# 21. Bean Validation

## 21.1 CreateInterviewRequest

```java
public class CreateInterviewRequest {

    @NotBlank
    @Size(min = 100, max = 20000)
    private String resumeText;

    @NotBlank
    @Size(min = 50, max = 10000)
    private String jdText;
}
```

## 21.2 SubmitAnswerRequest

```java
public class SubmitAnswerRequest {

    @NotBlank
    @Size(min = 1, max = 10000)
    private String answer;

    @NotBlank
    @Size(max = 128)
    private String clientRequestId;
}
```

---

# 22. ModelProvider 设计

V0.1 不做流式输出。

```java
public interface ModelProvider {

    <T> T generateJson(ModelRequest request, Class<T> responseType);

    String generateText(ModelRequest request);

}
```

## 22.1 ModelRequest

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

## 22.2 generateJson 统一职责

`generateJson()` 内部统一处理：

- 模型调用
- JSON 解析
- 字段校验
- 一次 JSON 修复或重试
- 记录 model_invocation
- 最终失败抛出明确异常

## 22.3 后置能力

V0.1 暂不实现：

- stream()
- capability()
- 多模型路由
- 降级模型
- 真实 DeepSeek 调用

---

# 23. MockModelProvider

## 23.1 purpose 类型

```text
PARSE_RESUME
PARSE_JD
GENERATE_PLAN
GENERATE_FIRST_QUESTION
GENERATE_NEXT_QUESTION
ASSESS_ANSWER
POLISH_REPORT
```

## 23.2 Mock 策略

`ASSESS_ANSWER` 可以按 answer 内容简单判断：

```text
answer 包含“不知道” → 低分
answer 长度 < 10 → 无效 / 低分
answer 包含 Redis / MySQL / 项目 → 中等分
answer 包含 原理 / 场景 / 优化 / 踩坑 → 高分
```

用于验证：

- 状态机
- 幂等
- 低分切换主题
- 追问上限
- 固定 10 轮
- 报告聚合

---

# 24. 异常策略

## 24.1 模型超时

```text
重试 1 次
仍失败：
    记录 model_invocation failure
    不推进状态
    question_turn 保持 ASSESSING
    幂等记录标记 FAILED
    允许同 request_hash 重试
```

## 24.2 JSON 格式错误

```text
尝试修复或重试 1 次
仍失败：
    不推进状态
    保持可重试
```

## 24.3 内容安全拒绝

```text
简历/JD解析阶段：
    创建失败，提示用户修改输入

回答评分阶段：
    当前轮保持 ASSESSING 或标记无效
    允许用户重试一次

多次触发：
    可以继续完成面试，但 confidence 降低
```

## 24.4 数据库失败

```text
事务回滚
session 保持原状态
不推进 turn_no
不生成下一题
允许重试
```

## 24.5 报告生成失败

```text
session 保持 REPORTING
不写入半成品 report
允许 report/retry
```

---

# 25. 事务边界

## 25.1 创建面试

推荐：

```text
事务外调用模型生成：
    resume parse
    jd parse
    plan
    first question
↓
模型成功后开启事务：
    保存 session
    保存 plan
    保存 first question
```

避免模型调用造成长事务。

## 25.2 提交回答

推荐三段式：

### 第一段事务

```text
校验幂等
校验 session 状态
校验当前 question_turn
保存 answer
question_turn.status = ASSESSING
```

### 事务外

```text
调用模型评分
```

### 第二段事务

```text
保存 turn_assessment
question_turn.status = ASSESSED
更新 answered_turn_count
计算 final decision
生成下一题或进入 REPORTING
保存幂等 response
```

如果第二段失败：

```text
不推进状态
允许重试
```

---

# 26. 最终 Flyway V1 建表脚本

文件名：

```text
V1__init_interview_schema.sql
```

脚本应直接创建最终结构，不要先执行旧版再 ALTER。

```sql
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
  topic VARCHAR(128),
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
```

---

# 27. 包结构

```text
com.xxx.interview
  ├─ candidate
  ├─ job
  ├─ interview
  ├─ assessment
  ├─ model
  ├─ skill
  └─ infrastructure
```

## 27.1 interview

核心：

```text
InterviewEngine
InterviewStateMachine
QuestionSelector
InterviewSession
QuestionTurn
InterviewPlan
```

## 27.2 assessment

核心：

```text
AssessmentScoreCalculator
SkillAssessmentAggregator
RiskClassifier
ConfidenceCalculator
MatchLevelCalculator
ReportAggregator
```

## 27.3 skill

核心：

```text
SkillId
SkillNormalizer
SkillDictionary
```

## 27.4 model

核心：

```text
ModelProvider
MockModelProvider
ModelRequest
ModelInvocationLogger
```

---

# 28. 核心服务接口

## 28.1 InterviewEngine

```java
public interface InterviewEngine {

    StartInterviewResult startInterview(String resumeText, String jdText);

    SubmitAnswerResult submitAnswer(
        String sessionId,
        String answer,
        String clientRequestId
    );

    InterviewReportResult generateReport(String sessionId);
}
```

## 28.2 Assessment Services

```java
public interface AssessmentScoreCalculator {
    BigDecimal calculateTurnScore(int correctness, int depth, int projectEvidence, int communication);
}
```

```java
public interface SkillAssessmentAggregator {
    List<SkillAssessmentResult> aggregate(String sessionId);
}
```

```java
public interface RiskClassifier {
    DiagnosisResult classify(String sessionId);
}
```

```java
public interface MatchLevelCalculator {
    MatchLevel calculate(MatchLevelInput input);
}
```

```java
public interface ConfidenceCalculator {
    ConfidenceLevel calculate(ConfidenceInput input);
}
```

---

# 29. Prompt 输出结构

## 29.1 评分输出 JSON

模型输出：

```json
{
  "scores": {
    "correctness": 3,
    "depth": 2,
    "projectEvidence": 1,
    "communication": 3
  },
  "modelSuggestion": "FOLLOW_UP",
  "nextQuestion": "AOF rewrite 期间的新写命令如何处理？",
  "reason": "候选人提到了 AOF，但没有覆盖 rewrite 期间的增量写入机制。",
  "riskTags": ["REDIS_AOF_WEAK"],
  "skillTags": ["Redis", "AOF"],
  "validAnswer": true
}
```

Java 层负责：

- 校验 1～5 分
- 标准化 skillTags
- 计算 turnScore
- 计算 finalDecision
- 决定是否采用 nextQuestion

---

# 30. 报告生成原则

报告不能由模型凭聊天记录自由发挥。

## 30.1 应用层先聚合

应用层生成：

```text
avgTurnScore
skillCoverage
skillAssessments
riskDiagnosis
evidenceMissing
matchLevel
answerQualityLevel
confidenceLevel
```

## 30.2 模型只润色

模型只能基于应用层聚合结果生成自然语言总结。

不得新增：

- 精确通过率
- 薪资预测
- 未在评分中出现的新风险
- 绝对化判断

---

# 31. 单元测试清单

## 31.1 状态测试

- 创建面试后状态为 IN_PROGRESS
- 第一题 turn_no = 1
- 第十题评分完成后状态为 REPORTING
- 报告生成成功后状态为 FINISHED
- REPORTING 状态不能继续提交回答
- FINISHED 状态不能继续提交回答

## 31.2 轮次测试

- answered_turn_count 初始为 0
- 每完成一轮评分后 +1
- answered_turn_count = 9 时提交后进入 REPORTING
- 不产生 turn_no = 11

## 31.3 状态机测试

- 模型建议 END 但未到 10 轮，系统不结束
- 当前主题连续追问 3 次，系统 NEXT_TOPIC
- 连续两次低分，系统 NEXT_TOPIC
- 第 10 轮强制 REPORTING
- 第一次无效回答 FOLLOW_UP，第二次 NEXT_TOPIC

## 31.4 幂等测试

- 同 clientRequestId 重复提交返回相同响应
- 同 clientRequestId 但 request_hash 不同返回 409
- PROCESSING 状态可恢复
- FAILED 状态同 request_hash 可重试
- 不同 clientRequestId 重复提交同一轮返回错误
- 并发提交不会产生两个相同 turn_no

## 31.5 question_turn 状态测试

- WAITING_ANSWER 保存答案后变 ASSESSING
- 模型失败后保持 ASSESSING
- 同一幂等请求可以继续评分
- 评分成功后变 ASSESSED

## 31.6 评分测试

- turnScore 按权重正确计算
- skillTags 正确标准化为 skillIds
- skillScore 按 skill_id 聚合
- skillCoverage 分母使用 requiredSkillSet
- 未覆盖技能标记 EVIDENCE_MISSING
- 未覆盖技能不判 HIGH_RISK
- 风险等级互斥优先级正确
- matchLevel 计算正确
- confidenceLevel 计算正确

## 31.7 报告测试

- REPORTING 状态可以生成报告
- 报告生成失败保持 REPORTING
- 报告成功后 FINISHED
- 同一 session 只能有一份 report
- 报告中不包含通过率

---

# 32. 开发顺序

Codex 请按以下顺序实现。

## Step 1：创建 Spring Boot 3 + Java 21 Maven 项目

依赖：

- spring-boot-starter-web
- spring-boot-starter-validation
- spring-boot-starter-data-jpa
- mysql-connector-j
- flyway-core
- junit
- lombok 可选

## Step 2：添加 Flyway V1 脚本

使用本文档第 26 节最终建表脚本。

## Step 3：实现枚举与实体

必须包含：

- InterviewStatus
- QuestionTurnStatus
- IdempotencyStatus
- ModelDecisionSuggestion
- FinalInterviewDecision
- SkillId
- DiagnosisLevel
- MatchLevel
- ConfidenceLevel

## Step 4：实现 SkillNormalizer

先用硬编码 Map。

## Step 5：实现 MockModelProvider

先不要接真实大模型。

## Step 6：实现评分算法服务

包括：

- AssessmentScoreCalculator
- SkillAssessmentAggregator
- RiskClassifier
- MatchLevelCalculator
- ConfidenceCalculator

## Step 7：实现 InterviewStateMachine

模型建议只作为输入，最终决策由 Java 规则给出。

## Step 8：实现幂等服务

包括：

- request_hash
- PROCESSING / SUCCEEDED / FAILED
- 相同 ID 不同请求拒绝
- ASSESSING 状态恢复

## Step 9：实现 InterviewEngine

跑通完整 10 轮。

## Step 10：实现 REST Controller

暂时不做前端。

## Step 11：补单元测试

先保证业务规则可靠，再接真实模型。

---

# 33. V0.1 验收标准

V0.1 完成必须满足：

1. 使用 MockModelProvider 能完整跑通 10 轮面试。
2. 第一题 turn_no = 1。
3. 第十轮评分完成后状态进入 REPORTING。
4. 报告生成成功后状态进入 FINISHED。
5. 模型 decision 只作为 suggestion。
6. Java 状态机产生 finalDecision。
7. 每轮 turnScore 由固定权重计算。
8. skillTags 会标准化为 skillIds。
9. skillScore、skillCoverage、risk、matchLevel、confidence 全部由应用层算法生成。
10. 未覆盖技能标记为 EVIDENCE_MISSING，不直接判 HIGH_RISK。
11. 风险等级互斥。
12. 提交回答支持 clientRequestId 幂等。
13. request_idempotency 支持 PROCESSING / SUCCEEDED / FAILED。
14. request_hash 不一致会拒绝。
15. question_turn 支持 WAITING_ANSWER / ASSESSING / ASSESSED。
16. 模型失败后不会卡死，允许同幂等请求恢复评分。
17. 同一 session 同一 turn_no 不会重复生成。
18. 报告接口可以单独重试。
19. 面试过程中接口不返回完整评分和风险标签。
20. Flyway V1 是最终完整建表脚本。
21. 所有关键规则有单元测试。

---

# 34. 当前阶段最高优先级

不要接真实 DeepSeek。

不要做页面。

不要做上传。

不要做登录。

不要做支付。

不要做语音。

先完成：

```text
Mock 全流程
+
状态机
+
评分算法
+
技能标准化
+
幂等恢复
+
报告聚合
+
单元测试
```

这部分完成后，这个项目才真正从 AI 套壳变成一个可控、可测试、可迭代的 Java 面试决策引擎。
