package com.aiinterview.agent.model;

import com.aiinterview.agent.interview.domain.DifficultyLevel;
import com.aiinterview.agent.interview.domain.ModelDecisionSuggestion;
import com.aiinterview.agent.interview.plan.*;
import com.aiinterview.agent.skill.SkillId;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@Primary
public class MockModelProvider implements ModelProvider {

    @Override
    public <T> T generateJson(ModelRequest request, Class<T> responseType) {
        Object result = switch (request.purpose()) {
            case PARSE_RESUME -> resumeProfile();
            case PARSE_JD -> jobProfile();
            case GENERATE_PLAN -> plan(request);
            case GENERATE_FIRST_QUESTION, GENERATE_NEXT_QUESTION -> question(request);
            case ASSESS_ANSWER -> assess(request);
            default -> throw new IllegalArgumentException("Unsupported JSON purpose: " + request.purpose());
        };
        return responseType.cast(result);
    }

    @Override
    public String generateText(ModelRequest request) {
        if (request.purpose() != ModelPurpose.POLISH_REPORT) {
            throw new IllegalArgumentException("Unsupported text purpose: " + request.purpose());
        }
        return "本次面试已完成。报告结论来自结构化评分，请优先复习风险技能并结合项目经历练习表达。";
    }

    private ResumeProfile resumeProfile() {
        return new ResumeProfile(8, "Java后端开发",
                List.of(SkillId.JAVA, SkillId.SPRING_BOOT, SkillId.REDIS, SkillId.MYSQL),
                List.of(new ProjectProfile("业务系统", "企业应用",
                        List.of(SkillId.SPRING_BOOT, SkillId.MYSQL, SkillId.REDIS))));
    }

    private JobProfile jobProfile() {
        return new JobProfile("Java高级开发工程师",
                List.of(SkillId.JAVA, SkillId.SPRING_BOOT, SkillId.MYSQL, SkillId.REDIS),
                List.of(SkillId.DOCKER, SkillId.KUBERNETES),
                List.of("业务开发", "性能优化", "问题排查"));
    }

    private InterviewPlanDocument plan(ModelRequest request) {
        ResumeProfile resume = (ResumeProfile) request.variables().getOrDefault("resumeProfile", resumeProfile());
        JobProfile job = (JobProfile) request.variables().getOrDefault("jobProfile", jobProfile());
        List<InterviewTopicPlan> topics = List.of(
                new InterviewTopicPlan("JAVA_CORE", "Java核心", true, 20, DifficultyLevel.MEDIUM,
                        List.of(SkillId.JAVA, SkillId.CONCURRENCY), 1),
                new InterviewTopicPlan("SPRING_CORE", "Spring Boot", true, 20, DifficultyLevel.MEDIUM,
                        List.of(SkillId.SPRING_BOOT, SkillId.SPRING), 2),
                new InterviewTopicPlan("MYSQL_CORE", "MySQL", true, 20, DifficultyLevel.MEDIUM,
                        List.of(SkillId.MYSQL, SkillId.MYSQL_INDEX, SkillId.MYSQL_TRANSACTION), 3),
                new InterviewTopicPlan("REDIS_CORE", "Redis", true, 20, DifficultyLevel.MEDIUM,
                        List.of(SkillId.REDIS, SkillId.REDIS_AOF, SkillId.REDIS_CACHE_PROBLEMS), 4),
                new InterviewTopicPlan("PROJECT_DESIGN", "项目与系统设计", false, 20, DifficultyLevel.HARD,
                        List.of(SkillId.PROJECT_EXPERIENCE, SkillId.SYSTEM_DESIGN), 5)
        );
        Set<SkillId> required = EnumSet.copyOf(job.requiredSkillIds());
        topics.stream().filter(InterviewTopicPlan::core).flatMap(t -> t.skillIds().stream()).forEach(required::add);
        return new InterviewPlanDocument(resume, job, required, topics,
                "重点考察 Java、Spring Boot、MySQL、Redis 和项目设计能力。");
    }

    private GeneratedQuestion question(ModelRequest request) {
        InterviewTopicPlan topic = (InterviewTopicPlan) request.variables().get("topic");
        int turnNo = (int) request.variables().getOrDefault("turnNo", 1);
        String question = switch (topic.topicId()) {
            case "JAVA_CORE" -> "请说明你在项目中使用 Java 并发解决过什么问题？";
            case "SPRING_CORE" -> "Spring Boot 自动配置的核心机制是什么？";
            case "MYSQL_CORE" -> "请结合项目说明一次 MySQL 索引优化经历。";
            case "REDIS_CORE" -> "你在项目中使用 Redis 解决过什么问题？";
            default -> "请描述一个你主导的问题排查或系统设计案例。";
        };
        if (turnNo > 5) {
            question = "进一步说明：" + question;
        }
        return new GeneratedQuestion(topic.topicId(), topic.name(), question, topic.skillIds());
    }

    private AnswerAssessmentResult assess(ModelRequest request) {
        String answer = String.valueOf(request.variables().getOrDefault("answer", "")).trim();
        @SuppressWarnings("unchecked")
        List<SkillId> questionSkills = (List<SkillId>) request.variables().getOrDefault("questionSkillIds", List.of());
        List<String> skillTags = questionSkills.stream().map(Enum::name).toList();
        boolean valid = answer.length() >= 10;
        String normalized = answer.toLowerCase(Locale.ROOT);
        if (!valid || normalized.contains("不知道")) {
            return new AnswerAssessmentResult(1, 1, 1, 2, ModelDecisionSuggestion.NEXT_TOPIC,
                    null, "回答缺少有效技术内容。", List.of("ANSWER_WEAK"), skillTags, valid);
        }
        boolean strong = containsAny(answer, "原理", "场景", "优化", "踩坑");
        boolean medium = containsAny(normalized, "redis", "mysql", "java", "spring", "项目");
        if (strong) {
            return new AnswerAssessmentResult(4, 4, 4, 4, ModelDecisionSuggestion.FOLLOW_UP,
                    "请继续说明关键取舍和验证方式。", "回答包含原理、场景或优化证据。",
                    List.of(), skillTags, true);
        }
        if (medium) {
            return new AnswerAssessmentResult(3, 3, 3, 3, ModelDecisionSuggestion.FOLLOW_UP,
                    "请进一步说明底层原理。", "回答方向正确，但深度一般。",
                    List.of(), skillTags, true);
        }
        return new AnswerAssessmentResult(2, 2, 2, 3, ModelDecisionSuggestion.NEXT_TOPIC,
                null, "回答与技术点关联较弱。", List.of("DEPTH_WEAK"), List.of(), true);
    }

    private boolean containsAny(String text, String... values) {
        return Arrays.stream(values).anyMatch(text::contains);
    }
}
