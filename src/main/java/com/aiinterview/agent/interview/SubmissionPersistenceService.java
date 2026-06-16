package com.aiinterview.agent.interview;

import com.aiinterview.agent.infrastructure.persistence.*;
import com.aiinterview.agent.interview.api.QuestionView;
import com.aiinterview.agent.interview.api.SubmitAnswerResult;
import com.aiinterview.agent.interview.domain.FinalInterviewDecision;
import com.aiinterview.agent.interview.domain.IdempotencyStatus;
import com.aiinterview.agent.interview.domain.InterviewStatus;
import com.aiinterview.agent.model.AnswerAssessmentResult;
import com.aiinterview.agent.model.GeneratedQuestion;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

@Service
public class SubmissionPersistenceService {

    private static final String REQUEST_TYPE = "SUBMIT_ANSWER";

    private final InterviewSessionRepository sessionRepository;
    private final QuestionTurnRepository turnRepository;
    private final TurnAssessmentRepository assessmentRepository;
    private final RequestIdempotencyRepository idempotencyRepository;
    private final ObjectMapper objectMapper;

    public SubmissionPersistenceService(
            InterviewSessionRepository sessionRepository,
            QuestionTurnRepository turnRepository,
            TurnAssessmentRepository assessmentRepository,
            RequestIdempotencyRepository idempotencyRepository,
            ObjectMapper objectMapper) {
        this.sessionRepository = sessionRepository;
        this.turnRepository = turnRepository;
        this.assessmentRepository = assessmentRepository;
        this.idempotencyRepository = idempotencyRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public BeginSubmission begin(String sessionId, String answer, String clientRequestId) {
        String requestHash = hash(sessionId, answer);
        var existing = idempotencyRepository.findForUpdate(sessionId, clientRequestId, REQUEST_TYPE);
        boolean newlyCreated = existing.isEmpty();
        RequestIdempotencyEntity idempotency = existing
                .orElseGet(() -> createIdempotency(sessionId, clientRequestId, requestHash));

        if (!idempotency.getRequestHash().equals(requestHash)) {
            throw new InterviewException(HttpStatus.CONFLICT, "IDEMPOTENCY_HASH_MISMATCH",
                    "相同 clientRequestId 不能提交不同内容。");
        }
        if (idempotency.getStatus() == IdempotencyStatus.SUCCEEDED) {
            return BeginSubmission.completed(read(idempotency.getResponseJson(), SubmitAnswerResult.class));
        }
        if (idempotency.getStatus() == IdempotencyStatus.PROCESSING && !newlyCreated) {
            throw new InterviewException(HttpStatus.CONFLICT, "REQUEST_PROCESSING", "请求处理中，请稍后重试。");
        }
        if (idempotency.getStatus() == IdempotencyStatus.FAILED) {
            if ("CONTENT_SAFETY_REJECTED".equals(idempotency.getErrorCode())) {
                throw new InterviewException(HttpStatus.CONFLICT, "CLIENT_REQUEST_ID_REJECTED",
                        "内容安全拒绝后必须使用新的 clientRequestId。");
            }
            idempotency.retry();
        }

        InterviewSessionEntity session = sessionRepository.findBySessionIdForUpdate(sessionId)
                .orElseThrow(() -> notFound("面试不存在。"));
        if (session.getStatus() != InterviewStatus.IN_PROGRESS) {
            throw new InterviewException(HttpStatus.CONFLICT, "INVALID_SESSION_STATUS", "当前状态不能提交回答。");
        }

        QuestionTurnEntity turn = turnRepository
                .findFirstBySessionIdAndStatusOrderByTurnNoAsc(
                        sessionId, com.aiinterview.agent.interview.domain.QuestionTurnStatus.ASSESSING)
                .orElseGet(() -> turnRepository.findFirstBySessionIdAndStatusOrderByTurnNoAsc(
                                sessionId, com.aiinterview.agent.interview.domain.QuestionTurnStatus.WAITING_ANSWER)
                        .orElseThrow(() -> new InterviewException(HttpStatus.CONFLICT,
                                "NO_ACTIVE_QUESTION", "没有等待回答的问题。")));

        if (turn.getStatus() == com.aiinterview.agent.interview.domain.QuestionTurnStatus.WAITING_ANSWER) {
            turn.startAssessing(answer);
            turnRepository.save(turn);
        } else if (!answer.equals(turn.getAnswer())) {
            throw new InterviewException(HttpStatus.CONFLICT, "ANSWER_ALREADY_SUBMITTED",
                    "当前问题已有回答正在评分。");
        }
        return BeginSubmission.started(turn.getId(), turn.getTurnNo(), turn.getTopicId(), turn.getAnswer());
    }

    @Transactional
    public SubmitAnswerResult complete(String sessionId, String clientRequestId,
                                       AnswerAssessmentResult assessment, BigDecimal turnScore,
                                       FinalInterviewDecision decision, GeneratedQuestion nextQuestion,
                                       List<String> normalizedSkillIds) {
        RequestIdempotencyEntity idempotency = idempotencyRepository
                .findForUpdate(sessionId, clientRequestId, REQUEST_TYPE)
                .orElseThrow(() -> new IllegalStateException("Missing idempotency record"));
        InterviewSessionEntity session = sessionRepository.findBySessionIdForUpdate(sessionId)
                .orElseThrow(() -> notFound("面试不存在。"));
        QuestionTurnEntity turn = turnRepository
                .findFirstBySessionIdAndStatusOrderByTurnNoAsc(
                        sessionId, com.aiinterview.agent.interview.domain.QuestionTurnStatus.ASSESSING)
                .orElseThrow(() -> new InterviewException(HttpStatus.CONFLICT,
                        "NO_ASSESSING_TURN", "没有等待评分的问题。"));

        if (assessmentRepository.findByQuestionTurnId(turn.getId()).isEmpty()) {
            assessmentRepository.save(new TurnAssessmentEntity(
                    turn.getId(), assessment.correctness(), assessment.depth(),
                    assessment.projectEvidence(), assessment.communication(), turnScore,
                    assessment.modelSuggestion(), decision, assessment.nextQuestion(), assessment.reason(),
                    write(assessment.riskTags()), write(assessment.skillTags()),
                    write(normalizedSkillIds), assessment.validAnswer()));
            turn.markAssessed();
            turnRepository.save(turn);
            session.incrementAnsweredTurnCount();
        }

        QuestionView nextQuestionView = null;
        if (session.getAnsweredTurnCount() >= session.getMaxTurns()) {
            session.setStatus(InterviewStatus.REPORTING);
        } else {
            if (nextQuestion == null) {
                throw new IllegalStateException("Next question is required before the final turn");
            }
            int nextTurnNo = session.getAnsweredTurnCount() + 1;
            QuestionTurnEntity next = new QuestionTurnEntity(
                    sessionId, nextTurnNo, nextQuestion.topicId(), nextQuestion.topic(),
                    write(nextQuestion.skillIds()), nextQuestion.question());
            turnRepository.save(next);
            nextQuestionView = new QuestionView(nextTurnNo, nextQuestion.topic(), nextQuestion.question());
        }
        sessionRepository.save(session);

        SubmitAnswerResult response = new SubmitAnswerResult(
                sessionId, session.getStatus(), session.getAnsweredTurnCount(), session.getMaxTurns(),
                nextQuestionView, session.getStatus() == InterviewStatus.REPORTING,
                session.getStatus() == InterviewStatus.REPORTING ? "面试已结束，可以生成报告。" : null);
        idempotency.markSucceeded(write(response));
        idempotencyRepository.save(idempotency);
        return response;
    }

    @Transactional
    public void markFailure(String sessionId, String clientRequestId, String errorCode, boolean restoreAnswer) {
        idempotencyRepository.findForUpdate(sessionId, clientRequestId, REQUEST_TYPE).ifPresent(record -> {
            record.markFailed(errorCode);
            idempotencyRepository.save(record);
        });
        if (restoreAnswer) {
            turnRepository.findFirstBySessionIdAndStatusOrderByTurnNoAsc(
                            sessionId, com.aiinterview.agent.interview.domain.QuestionTurnStatus.ASSESSING)
                    .ifPresent(turn -> {
                        turn.restoreWaitingAnswer();
                        turnRepository.save(turn);
                    });
        }
    }

    private RequestIdempotencyEntity createIdempotency(String sessionId, String clientRequestId, String hash) {
        try {
            return idempotencyRepository.saveAndFlush(
                    new RequestIdempotencyEntity(sessionId, clientRequestId, REQUEST_TYPE, hash));
        } catch (DataIntegrityViolationException exception) {
            throw new InterviewException(HttpStatus.CONFLICT, "REQUEST_PROCESSING", "请求处理中，请稍后重试。");
        }
    }

    private String hash(String sessionId, String answer) {
        String normalized = REQUEST_TYPE + "|" + sessionId + "|" + answer.trim().replaceAll("\\s+", " ");
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(normalized.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize data", exception);
        }
    }

    private <T> T read(String value, Class<T> type) {
        try {
            return objectMapper.readValue(value, type);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to deserialize data", exception);
        }
    }

    private InterviewException notFound(String message) {
        return new InterviewException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }

    public record BeginSubmission(
            boolean alreadyCompleted,
            SubmitAnswerResult previousResponse,
            Long questionTurnId,
            int turnNo,
            String topicId,
            String answer
    ) {
        static BeginSubmission completed(SubmitAnswerResult response) {
            return new BeginSubmission(true, response, null, 0, null, null);
        }

        static BeginSubmission started(Long questionTurnId, int turnNo, String topicId, String answer) {
            return new BeginSubmission(false, null, questionTurnId, turnNo, topicId, answer);
        }
    }
}
