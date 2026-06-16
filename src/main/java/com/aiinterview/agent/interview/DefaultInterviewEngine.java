package com.aiinterview.agent.interview;

import com.aiinterview.agent.assessment.AssessmentScoreCalculator;
import com.aiinterview.agent.assessment.ReportAggregator;
import com.aiinterview.agent.assessment.domain.DiagnosisLevel;
import com.aiinterview.agent.infrastructure.persistence.*;
import com.aiinterview.agent.interview.api.*;
import com.aiinterview.agent.interview.domain.FinalInterviewDecision;
import com.aiinterview.agent.interview.domain.InterviewStatus;
import com.aiinterview.agent.interview.plan.InterviewPlanDocument;
import com.aiinterview.agent.interview.plan.InterviewTopicPlan;
import com.aiinterview.agent.interview.plan.JobProfile;
import com.aiinterview.agent.interview.plan.ResumeProfile;
import com.aiinterview.agent.model.*;
import com.aiinterview.agent.skill.SkillId;
import com.aiinterview.agent.skill.SkillNormalizer;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class DefaultInterviewEngine implements InterviewEngine {

    private final ModelProvider modelProvider;
    private final InterviewLifecyclePersistenceService lifecyclePersistence;
    private final SubmissionPersistenceService submissionPersistence;
    private final InterviewSessionRepository sessionRepository;
    private final InterviewPlanRepository planRepository;
    private final QuestionTurnRepository turnRepository;
    private final TurnAssessmentRepository assessmentRepository;
    private final InterviewReportRepository reportRepository;
    private final AssessmentScoreCalculator scoreCalculator;
    private final InterviewStateMachine stateMachine;
    private final QuestionSelector questionSelector;
    private final SkillNormalizer skillNormalizer;
    private final ReportAggregator reportAggregator;
    private final ObjectMapper objectMapper;

    public DefaultInterviewEngine(
            ModelProvider modelProvider,
            InterviewLifecyclePersistenceService lifecyclePersistence,
            SubmissionPersistenceService submissionPersistence,
            InterviewSessionRepository sessionRepository,
            InterviewPlanRepository planRepository,
            QuestionTurnRepository turnRepository,
            TurnAssessmentRepository assessmentRepository,
            InterviewReportRepository reportRepository,
            AssessmentScoreCalculator scoreCalculator,
            InterviewStateMachine stateMachine,
            QuestionSelector questionSelector,
            SkillNormalizer skillNormalizer,
            ReportAggregator reportAggregator,
            ObjectMapper objectMapper) {
        this.modelProvider = modelProvider;
        this.lifecyclePersistence = lifecyclePersistence;
        this.submissionPersistence = submissionPersistence;
        this.sessionRepository = sessionRepository;
        this.planRepository = planRepository;
        this.turnRepository = turnRepository;
        this.assessmentRepository = assessmentRepository;
        this.reportRepository = reportRepository;
        this.scoreCalculator = scoreCalculator;
        this.stateMachine = stateMachine;
        this.questionSelector = questionSelector;
        this.skillNormalizer = skillNormalizer;
        this.reportAggregator = reportAggregator;
        this.objectMapper = objectMapper;
    }

    @Override
    public StartInterviewResult startInterview(String resumeText, String jdText) {
        String sessionId = UUID.randomUUID().toString();
        ResumeProfile resume = modelProvider.generateJson(
                request(ModelPurpose.PARSE_RESUME, sessionId, Map.of("resumeText", resumeText)),
                ResumeProfile.class);
        JobProfile job = modelProvider.generateJson(
                request(ModelPurpose.PARSE_JD, sessionId, Map.of("jdText", jdText)),
                JobProfile.class);
        InterviewPlanDocument plan = modelProvider.generateJson(
                request(ModelPurpose.GENERATE_PLAN, sessionId,
                        Map.of("resumeProfile", resume, "jobProfile", job)),
                InterviewPlanDocument.class);
        InterviewTopicPlan firstTopic = plan.topics().stream()
                .filter(InterviewTopicPlan::core)
                .min(Comparator.comparingInt(InterviewTopicPlan::order))
                .orElseThrow();
        GeneratedQuestion firstQuestion = modelProvider.generateJson(
                request(ModelPurpose.GENERATE_FIRST_QUESTION, sessionId,
                        Map.of("topic", firstTopic, "turnNo", 1)),
                GeneratedQuestion.class);
        lifecyclePersistence.create(sessionId, resumeText, jdText, plan, plan.planSummary(), firstQuestion);
        return new StartInterviewResult(sessionId, InterviewStatus.IN_PROGRESS, 10, 0,
                plan.planSummary(), new QuestionView(1, firstQuestion.topic(), firstQuestion.question()));
    }

    @Override
    public SubmitAnswerResult submitAnswer(String sessionId, String answer, String clientRequestId) {
        SubmissionPersistenceService.BeginSubmission begin =
                submissionPersistence.begin(sessionId, answer, clientRequestId);
        if (begin.alreadyCompleted()) {
            return begin.previousResponse();
        }

        try {
            InterviewSessionEntity session = requireSession(sessionId);
            InterviewPlanDocument plan = requirePlan(sessionId);
            List<QuestionTurnEntity> turns = turnRepository.findBySessionIdOrderByTurnNoAsc(sessionId);
            QuestionTurnEntity currentTurn = turns.stream()
                    .filter(turn -> turn.getId().equals(begin.questionTurnId()))
                    .findFirst().orElseThrow();
            List<SkillId> questionSkills = readSkills(currentTurn.getSkillIdsJson());

            AnswerAssessmentResult assessment = modelProvider.generateJson(
                    request(ModelPurpose.ASSESS_ANSWER, sessionId,
                            Map.of("answer", answer, "question", currentTurn.getQuestion(),
                                    "questionSkillIds", questionSkills)),
                    AnswerAssessmentResult.class);
            BigDecimal turnScore = scoreCalculator.calculate(
                    assessment.correctness(), assessment.depth(),
                    assessment.projectEvidence(), assessment.communication());

            List<TurnAssessmentEntity> previousAssessments = assessmentsFor(turns);
            InterviewStateMachine.DecisionContext context = buildDecisionContext(
                    session, plan, turns, currentTurn, previousAssessments, assessment);
            FinalInterviewDecision decision = stateMachine.decide(context);

            GeneratedQuestion nextQuestion = null;
            if (decision != FinalInterviewDecision.REPORTING) {
                InterviewTopicPlan selectedTopic =
                        questionSelector.select(plan, turns, currentTurn.getTopicId(), decision);
                nextQuestion = modelProvider.generateJson(
                        request(ModelPurpose.GENERATE_NEXT_QUESTION, sessionId,
                                Map.of("topic", selectedTopic,
                                        "turnNo", session.getAnsweredTurnCount() + 2,
                                        "previousQuestion", currentTurn.getQuestion())),
                        GeneratedQuestion.class);
            }

            Set<SkillId> normalized = skillNormalizer.normalizeAll(assessment.skillTags());
            List<String> normalizedIds = normalized.stream().map(Enum::name).toList();
            return submissionPersistence.complete(
                    sessionId, clientRequestId, assessment, turnScore, decision, nextQuestion, normalizedIds);
        } catch (ContentSafetyRejectedException exception) {
            submissionPersistence.markFailure(sessionId, clientRequestId, "CONTENT_SAFETY_REJECTED", true);
            throw new InterviewException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "CONTENT_SAFETY_REJECTED", "回答无法处理，请修改后使用新的 clientRequestId 提交。");
        } catch (RuntimeException exception) {
            submissionPersistence.markFailure(sessionId, clientRequestId, "ASSESSMENT_FAILED", false);
            throw exception;
        }
    }

    @Override
    public InterviewStateResult getState(String sessionId) {
        InterviewSessionEntity session = requireSession(sessionId);
        QuestionView current = turnRepository.findFirstBySessionIdAndStatusOrderByTurnNoAsc(
                        sessionId, com.aiinterview.agent.interview.domain.QuestionTurnStatus.WAITING_ANSWER)
                .map(turn -> new QuestionView(turn.getTurnNo(), turn.getTopic(), turn.getQuestion()))
                .orElse(null);
        return new InterviewStateResult(sessionId, session.getStatus(), session.getAnsweredTurnCount(),
                session.getMaxTurns(), current);
    }

    @Override
    public InterviewReportResult generateReport(String sessionId) {
        InterviewSessionEntity session = requireSession(sessionId);
        if (session.getStatus() != InterviewStatus.REPORTING) {
            throw new InterviewException(HttpStatus.CONFLICT, "INVALID_SESSION_STATUS",
                    "只有 REPORTING 状态可以生成报告。");
        }
        InterviewPlanDocument plan = requirePlan(sessionId);
        List<QuestionTurnEntity> turns = turnRepository.findBySessionIdOrderByTurnNoAsc(sessionId);
        List<TurnAssessmentEntity> assessments = assessmentsFor(turns);
        ReportAggregator.AggregatedReport aggregate =
                reportAggregator.aggregate(sessionId, plan, turns, assessments);
        String summary = modelProvider.generateText(
                request(ModelPurpose.POLISH_REPORT, sessionId, Map.of("aggregate", aggregate.details())));

        Map<String, Object> details = new LinkedHashMap<>(aggregate.details());
        details.put("summary", summary);
        InterviewReportEntity entity = new InterviewReportEntity(
                sessionId, aggregate.matchLevel(), aggregate.skillCoverage(),
                aggregate.answerQualityLevel(), aggregate.confidenceLevel(),
                aggregate.averageTurnScore(),
                write(skillsWithDiagnosis(aggregate, DiagnosisLevel.HIGH_RISK)),
                write(skillsWithDiagnosis(aggregate, DiagnosisLevel.MEDIUM_RISK)),
                write(skillsWithDiagnosis(aggregate, DiagnosisLevel.LOW_RISK)),
                write(skillsWithDiagnosis(aggregate, DiagnosisLevel.EVIDENCE_MISSING)),
                write(skillsWithDiagnosis(aggregate, DiagnosisLevel.STRENGTH)),
                write(List.of("优先复习高风险和证据不足技能", "结合真实项目练习结构化表达")),
                summary, write(details));
        lifecyclePersistence.saveReport(sessionId, entity, aggregate.entities());
        return toReportResult(entity, details);
    }

    @Override
    public InterviewReportResult getReport(String sessionId) {
        InterviewSessionEntity session = requireSession(sessionId);
        if (session.getStatus() != InterviewStatus.FINISHED) {
            throw new InterviewException(HttpStatus.CONFLICT, "REPORT_NOT_READY", "报告尚未生成。");
        }
        InterviewReportEntity report = reportRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new InterviewException(HttpStatus.NOT_FOUND, "REPORT_NOT_FOUND", "报告不存在。"));
        return toReportResult(report, readMap(report.getReportJson()));
    }

    private InterviewStateMachine.DecisionContext buildDecisionContext(
            InterviewSessionEntity session, InterviewPlanDocument plan,
            List<QuestionTurnEntity> turns, QuestionTurnEntity currentTurn,
            List<TurnAssessmentEntity> previous, AnswerAssessmentResult current) {
        Set<String> coveredTopicIds = turns.stream().map(QuestionTurnEntity::getTopicId).collect(Collectors.toSet());
        boolean uncoveredCore = plan.topics().stream()
                .filter(InterviewTopicPlan::core)
                .anyMatch(topic -> !coveredTopicIds.contains(topic.topicId()));
        int currentTopicQuestions = (int) turns.stream()
                .filter(turn -> Objects.equals(turn.getTopicId(), currentTurn.getTopicId())).count();

        Map<Long, QuestionTurnEntity> turnById = turns.stream()
                .collect(Collectors.toMap(QuestionTurnEntity::getId, Function.identity()));
        List<TurnAssessmentEntity> sameTopic = previous.stream()
                .filter(item -> {
                    QuestionTurnEntity turn = turnById.get(item.getQuestionTurnId());
                    return turn != null && Objects.equals(turn.getTopicId(), currentTurn.getTopicId());
                }).toList();
        int lowScores = trailingCount(sameTopic, item -> item.getCorrectness() <= 2)
                + (current.correctness() <= 2 ? 1 : 0);
        int invalidAnswers = trailingCount(sameTopic, item -> !item.isValidAnswer())
                + (!current.validAnswer() ? 1 : 0);

        return new InterviewStateMachine.DecisionContext(
                session.getAnsweredTurnCount() + 1, session.getMaxTurns(), currentTopicQuestions,
                lowScores, invalidAnswers, uncoveredCore, current.validAnswer(), current.modelSuggestion());
    }

    private int trailingCount(List<TurnAssessmentEntity> values,
                              java.util.function.Predicate<TurnAssessmentEntity> predicate) {
        int count = 0;
        for (int index = values.size() - 1; index >= 0 && predicate.test(values.get(index)); index--) {
            count++;
        }
        return count;
    }

    private List<TurnAssessmentEntity> assessmentsFor(List<QuestionTurnEntity> turns) {
        List<Long> ids = turns.stream().map(QuestionTurnEntity::getId).filter(Objects::nonNull).toList();
        return ids.isEmpty() ? List.of() : assessmentRepository.findByQuestionTurnIdIn(ids);
    }

    private List<String> skillsWithDiagnosis(ReportAggregator.AggregatedReport aggregate, DiagnosisLevel level) {
        return aggregate.skillResults().stream()
                .filter(item -> item.diagnosis() == level)
                .map(item -> item.skillId().name())
                .toList();
    }

    private InterviewReportResult toReportResult(InterviewReportEntity entity, Map<String, Object> details) {
        return new InterviewReportResult(entity.getSessionId(), InterviewStatus.FINISHED,
                entity.getMatchLevel(), entity.getSkillCoverage(), entity.getAnswerQualityLevel(),
                entity.getConfidenceLevel(), entity.getAvgTurnScore(), entity.getSummary(), details);
    }

    private InterviewSessionEntity requireSession(String sessionId) {
        return sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new InterviewException(HttpStatus.NOT_FOUND, "NOT_FOUND", "面试不存在。"));
    }

    private InterviewPlanDocument requirePlan(String sessionId) {
        InterviewPlanEntity entity = planRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new InterviewException(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "面试计划不存在。"));
        try {
            return objectMapper.readValue(entity.getPlanJson(), InterviewPlanDocument.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Invalid interview plan JSON", exception);
        }
    }

    private ModelRequest request(ModelPurpose purpose, String sessionId, Map<String, Object> variables) {
        return new ModelRequest(purpose, "", "", variables, 30, sessionId);
    }

    private List<SkillId> readSkills(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Invalid skill JSON", exception);
        }
    }

    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize report", exception);
        }
    }

    private Map<String, Object> readMap(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to deserialize report", exception);
        }
    }
}
