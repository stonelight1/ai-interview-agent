package com.aiinterview.agent.infrastructure.persistence;

import com.aiinterview.agent.interview.domain.QuestionTurnStatus;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "question_turn",
        uniqueConstraints = @UniqueConstraint(name = "uk_question_turn_session_turn", columnNames = {"session_id", "turn_no"}))
public class QuestionTurnEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, length = 64)
    private String sessionId;

    @Column(name = "turn_no", nullable = false)
    private int turnNo;

    @Column(name = "topic_id", length = 64)
    private String topicId;

    @Column(length = 128)
    private String topic;

    @Column(name = "skill_ids_json", nullable = false, columnDefinition = "LONGTEXT")
    private String skillIdsJson;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String question;

    @Column(columnDefinition = "MEDIUMTEXT")
    private String answer;

    @Column(name = "answer_duration_seconds")
    private Long answerDurationSeconds;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private QuestionTurnStatus status;

    @Column(name = "asked_at", nullable = false)
    private LocalDateTime askedAt;

    @Column(name = "answered_at")
    private LocalDateTime answeredAt;

    protected QuestionTurnEntity() {
    }

    public QuestionTurnEntity(String sessionId, int turnNo, String topicId, String topic,
                              String skillIdsJson, String question) {
        this.sessionId = sessionId;
        this.turnNo = turnNo;
        this.topicId = topicId;
        this.topic = topic;
        this.skillIdsJson = skillIdsJson;
        this.question = question;
        this.status = QuestionTurnStatus.WAITING_ANSWER;
        this.askedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getSessionId() { return sessionId; }
    public int getTurnNo() { return turnNo; }
    public String getTopicId() { return topicId; }
    public String getTopic() { return topic; }
    public String getSkillIdsJson() { return skillIdsJson; }
    public String getQuestion() { return question; }
    public String getAnswer() { return answer; }
    public QuestionTurnStatus getStatus() { return status; }
    public LocalDateTime getAnsweredAt() { return answeredAt; }

    public void startAssessing(String answer) {
        this.answer = answer;
        this.answeredAt = LocalDateTime.now();
        this.status = QuestionTurnStatus.ASSESSING;
    }

    public void markAssessed() {
        this.status = QuestionTurnStatus.ASSESSED;
    }

    public void restoreWaitingAnswer() {
        this.answer = null;
        this.answeredAt = null;
        this.status = QuestionTurnStatus.WAITING_ANSWER;
    }
}
