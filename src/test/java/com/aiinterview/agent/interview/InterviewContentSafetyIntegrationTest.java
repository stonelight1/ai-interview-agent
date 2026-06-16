package com.aiinterview.agent.interview;

import com.aiinterview.agent.infrastructure.persistence.QuestionTurnEntity;
import com.aiinterview.agent.infrastructure.persistence.QuestionTurnRepository;
import com.aiinterview.agent.interview.api.StartInterviewResult;
import com.aiinterview.agent.interview.domain.DifficultyLevel;
import com.aiinterview.agent.interview.domain.QuestionTurnStatus;
import com.aiinterview.agent.interview.plan.InterviewPlanDocument;
import com.aiinterview.agent.interview.plan.InterviewTopicPlan;
import com.aiinterview.agent.interview.plan.JobProfile;
import com.aiinterview.agent.interview.plan.ResumeProfile;
import com.aiinterview.agent.model.GeneratedQuestion;
import com.aiinterview.agent.model.ModelProvider;
import com.aiinterview.agent.model.ModelRequest;
import com.aiinterview.agent.skill.SkillId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
class InterviewContentSafetyIntegrationTest {

    @Autowired
    private InterviewEngine interviewEngine;

    @Autowired
    private QuestionTurnRepository turnRepository;

    @MockBean
    private ModelProvider modelProvider;

    @Test
    void contentSafetyRejectedAnswerRestoresWaitingTurnAndRejectsSameRequestId() {
        stubModelProvider();
        StartInterviewResult started = interviewEngine.startInterview(resumeText(), jdText());
        String requestId = UUID.randomUUID().toString();

        assertThatThrownBy(() -> interviewEngine.submitAnswer(started.sessionId(), "这是一段会被安全策略拒绝的回答", requestId))
                .isInstanceOf(InterviewException.class)
                .extracting("code")
                .isEqualTo("CONTENT_SAFETY_REJECTED");

        QuestionTurnEntity turn = turnRepository.findBySessionIdAndTurnNo(started.sessionId(), 1).orElseThrow();
        assertThat(turn.getStatus()).isEqualTo(QuestionTurnStatus.WAITING_ANSWER);
        assertThat(turn.getAnswer()).isNull();
        assertThat(turn.getAnsweredAt()).isNull();

        assertThatThrownBy(() -> interviewEngine.submitAnswer(started.sessionId(), "修改后的回答", requestId))
                .isInstanceOf(InterviewException.class)
                .extracting("code")
                .isEqualTo("IDEMPOTENCY_HASH_MISMATCH");

        assertThatThrownBy(() -> interviewEngine.submitAnswer(started.sessionId(),
                "这是一段会被安全策略拒绝的回答", requestId))
                .isInstanceOf(InterviewException.class)
                .extracting("code")
                .isEqualTo("CLIENT_REQUEST_ID_REJECTED");
    }

    @SuppressWarnings("unchecked")
    private void stubModelProvider() {
        when(modelProvider.generateJson(any(ModelRequest.class), any(Class.class))).thenAnswer(invocation -> {
            ModelRequest request = invocation.getArgument(0);
            return switch (request.purpose()) {
                case PARSE_RESUME -> resume();
                case PARSE_JD -> job();
                case GENERATE_PLAN -> plan();
                case GENERATE_FIRST_QUESTION, GENERATE_NEXT_QUESTION -> question();
                case ASSESS_ANSWER -> throw new ContentSafetyRejectedException("rejected");
                default -> throw new IllegalArgumentException("Unsupported JSON purpose: " + request.purpose());
            };
        });
    }

    private ResumeProfile resume() {
        return new ResumeProfile(8, "Java后端开发",
                List.of(SkillId.JAVA, SkillId.SPRING_BOOT, SkillId.MYSQL, SkillId.REDIS), List.of());
    }

    private JobProfile job() {
        return new JobProfile("Java高级开发工程师",
                List.of(SkillId.JAVA, SkillId.SPRING_BOOT, SkillId.MYSQL, SkillId.REDIS),
                List.of(), List.of());
    }

    private InterviewPlanDocument plan() {
        List<InterviewTopicPlan> topics = List.of(
                topic("JAVA_CORE", true, 20, 1, SkillId.JAVA),
                topic("SPRING_CORE", true, 20, 2, SkillId.SPRING_BOOT),
                topic("MYSQL_CORE", true, 20, 3, SkillId.MYSQL),
                topic("REDIS_CORE", true, 20, 4, SkillId.REDIS),
                topic("PROJECT_DESIGN", false, 20, 5, SkillId.SYSTEM_DESIGN));
        return new InterviewPlanDocument(resume(), job(),
                Set.of(SkillId.JAVA, SkillId.SPRING_BOOT, SkillId.MYSQL, SkillId.REDIS),
                topics, "plan");
    }

    private InterviewTopicPlan topic(String id, boolean core, int weight, int order, SkillId skill) {
        return new InterviewTopicPlan(id, id, core, weight, DifficultyLevel.MEDIUM, List.of(skill), order);
    }

    private GeneratedQuestion question() {
        return new GeneratedQuestion("JAVA_CORE", "JAVA_CORE", "请说明 Java 并发经验。", List.of(SkillId.JAVA));
    }

    private String resumeText() {
        return "8年Java后端开发经验，熟悉Java、Spring Boot、MySQL、Redis。负责核心系统开发、性能优化和问题排查。";
    }

    private String jdText() {
        return "招聘Java高级开发工程师，要求熟悉Java、Spring Boot、MySQL、Redis，并具备系统设计和线上问题排查能力。";
    }
}
