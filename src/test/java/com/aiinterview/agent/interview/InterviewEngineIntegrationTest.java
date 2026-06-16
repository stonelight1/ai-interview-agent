package com.aiinterview.agent.interview;

import com.aiinterview.agent.infrastructure.persistence.InterviewPlanRepository;
import com.aiinterview.agent.infrastructure.persistence.QuestionTurnRepository;
import com.aiinterview.agent.interview.api.InterviewReportResult;
import com.aiinterview.agent.interview.api.StartInterviewResult;
import com.aiinterview.agent.interview.api.SubmitAnswerResult;
import com.aiinterview.agent.interview.domain.InterviewStatus;
import com.aiinterview.agent.interview.plan.InterviewPlanDocument;
import com.aiinterview.agent.skill.SkillId;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class InterviewEngineIntegrationTest {

    @Autowired
    private InterviewEngine interviewEngine;

    @Autowired
    private QuestionTurnRepository turnRepository;

    @Autowired
    private InterviewPlanRepository planRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void completesTenTurnsAndGeneratesReport() {
        StartInterviewResult started = interviewEngine.startInterview(resume(), jd());

        assertThat(started.status()).isEqualTo(InterviewStatus.IN_PROGRESS);
        assertThat(started.firstQuestion().turnNo()).isEqualTo(1);

        SubmitAnswerResult last = null;
        for (int turn = 1; turn <= 10; turn++) {
            last = interviewEngine.submitAnswer(
                    started.sessionId(),
                    "我结合项目场景说明实现原理、优化过程和踩坑经验，第 " + turn + " 轮。",
                    UUID.randomUUID().toString());
        }

        assertThat(last).isNotNull();
        assertThat(last.status()).isEqualTo(InterviewStatus.REPORTING);
        assertThat(last.answeredTurnCount()).isEqualTo(10);
        assertThat(turnRepository.findBySessionIdOrderByTurnNoAsc(started.sessionId()))
                .extracting(turn -> turn.getTurnNo())
                .containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);

        InterviewReportResult report = interviewEngine.generateReport(started.sessionId());
        assertThat(report.status()).isEqualTo(InterviewStatus.FINISHED);
        assertThat(report.skillCoverage()).isBetween(0, 100);
        assertThat(report.summary()).doesNotContain("通过率");
    }

    @Test
    void replaysSuccessfulIdempotentResponse() {
        StartInterviewResult started = interviewEngine.startInterview(resume(), jd());
        String requestId = UUID.randomUUID().toString();
        String answer = "我在项目中使用 Java 和 Redis，并结合原理做过性能优化。";

        SubmitAnswerResult first = interviewEngine.submitAnswer(started.sessionId(), answer, requestId);
        SubmitAnswerResult repeated = interviewEngine.submitAnswer(started.sessionId(), answer, requestId);

        assertThat(repeated).isEqualTo(first);
        assertThat(turnRepository.findBySessionIdOrderByTurnNoAsc(started.sessionId())).hasSize(2);
    }

    @Test
    void persistsCompletePlanAndQuestionSkillIds() throws Exception {
        StartInterviewResult started = interviewEngine.startInterview(resume(), jd());

        InterviewPlanDocument plan = objectMapper.readValue(
                planRepository.findBySessionId(started.sessionId()).orElseThrow().getPlanJson(),
                InterviewPlanDocument.class);

        assertThat(plan.resumeProfile()).isNotNull();
        assertThat(plan.jobProfile()).isNotNull();
        assertThat(plan.requiredSkillSet()).contains(SkillId.JAVA, SkillId.SPRING_BOOT, SkillId.MYSQL, SkillId.REDIS);
        assertThat(plan.topics()).hasSizeBetween(4, 6);
        assertThat(plan.topics()).filteredOn(topic -> topic.core()).hasSizeGreaterThanOrEqualTo(3);
        assertThat(plan.topics().stream().mapToInt(topic -> topic.weight()).sum()).isEqualTo(100);

        assertThat(turnRepository.findBySessionIdAndTurnNo(started.sessionId(), 1).orElseThrow().getSkillIdsJson())
                .contains("JAVA");
    }

    private String resume() {
        return """
                8年Java后端开发经验，熟悉Java、Spring Boot、MySQL、Redis和消息队列。
                负责过企业业务系统开发、性能优化与线上问题排查，具备完整项目交付经验。
                在项目中负责核心模块设计、数据库索引优化、缓存治理和服务稳定性建设。
                """;
    }

    private String jd() {
        return """
                招聘Java高级开发工程师，要求熟悉Java、Spring Boot、MySQL、Redis和微服务。
                需要具备系统设计、性能优化、问题排查能力，有Docker或Kubernetes经验优先。
                """;
    }
}
