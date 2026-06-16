# AI Java Interview Agent

这是一个受控 Java 面试引擎的 V0.1 后端版本。当前使用模拟模型，已实现：

- 固定 10 轮面试
- 由应用控制的追问决策
- 加权回答评分
- 标准化技能 ID
- 基于交集计算的技能覆盖率
- 互斥的风险、通过、优势和证据不足诊断
- 基于数据库锁的幂等回答提交
- 报告聚合和可重试的报告生成

## 环境要求

- Java 21
- Maven 3.9+
- MySQL 5.7

## API

- `POST /api/interviews`
- `POST /api/interviews/{sessionId}/turns`
- `GET /api/interviews/{sessionId}`
- `POST /api/interviews/{sessionId}/report`
- `POST /api/interviews/{sessionId}/report/retry`
- `GET /api/interviews/{sessionId}/report`

真实模型集成、前端、认证、文件上传和支付能力不包含在 V0.1 范围内。
