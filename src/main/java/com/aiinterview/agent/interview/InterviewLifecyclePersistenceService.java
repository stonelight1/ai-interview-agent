package com.aiinterview.agent.interview;

import com.aiinterview.agent.interview.domain.InterviewStatus;
import com.aiinterview.agent.infrastructure.persistence.*;
import com.aiinterview.agent.model.GeneratedQuestion;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InterviewLifecyclePersistenceService {

    private final InterviewSessionRepository sessionRepository;
    private final InterviewPlanRepository planRepository;
    private final QuestionTurnRepository turnRepository;
    private final InterviewReportRepository reportRepository;
    private final SkillAssessmentRepository skillAssessmentRepository;
    private final ObjectMapper objectMapper;

    public InterviewLifecyclePersistenceService(
            InterviewSessionRepository sessionRepository,
            InterviewPlanRepository planRepository,
            QuestionTurnRepository turnRepository,
            InterviewReportRepository reportRepository,
            SkillAssessmentRepository skillAssessmentRepository,
            ObjectMapper objectMapper) {
        this.sessionRepository = sessionRepository;
        this.planRepository = planRepository;
        this.turnRepository = turnRepository;
        this.reportRepository = reportRepository;
        this.skillAssessmentRepository = skillAssessmentRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void create(String sessionId, String resumeText, String jdText,
                       Object plan, String planSummary, GeneratedQuestion firstQuestion) {
        InterviewSessionEntity session = new InterviewSessionEntity(sessionId, resumeText, jdText);
        session.setStatus(InterviewStatus.IN_PROGRESS);
        sessionRepository.save(session);
        planRepository.save(new InterviewPlanEntity(sessionId, write(plan), planSummary));
        turnRepository.save(new QuestionTurnEntity(sessionId, 1, firstQuestion.topicId(),
                firstQuestion.topic(), write(firstQuestion.skillIds()), firstQuestion.question()));
    }

    @Transactional
    public void saveReport(String sessionId, InterviewReportEntity report,
                           java.util.List<SkillAssessmentEntity> skillAssessments) {
        InterviewSessionEntity session = sessionRepository.findBySessionIdForUpdate(sessionId)
                .orElseThrow(() -> new InterviewException(HttpStatus.NOT_FOUND, "NOT_FOUND", "面试不存在。"));
        if (session.getStatus() != InterviewStatus.REPORTING) {
            throw new InterviewException(HttpStatus.CONFLICT, "INVALID_SESSION_STATUS", "当前状态不能生成报告。");
        }
        reportRepository.findBySessionId(sessionId).ifPresent(existing -> {
            throw new InterviewException(HttpStatus.CONFLICT, "REPORT_EXISTS", "报告已经生成。");
        });
        skillAssessmentRepository.deleteBySessionId(sessionId);
        skillAssessmentRepository.saveAll(skillAssessments);
        reportRepository.save(report);
        session.finish();
        sessionRepository.save(session);
    }

    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize data", exception);
        }
    }
}
