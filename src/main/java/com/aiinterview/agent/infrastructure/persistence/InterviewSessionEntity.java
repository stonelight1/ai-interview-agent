package com.aiinterview.agent.infrastructure.persistence;

import com.aiinterview.agent.interview.domain.InterviewStatus;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "interview_session")
public class InterviewSessionEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, unique = true, length = 64)
    private String sessionId;

    @Column(name = "resume_text", nullable = false, columnDefinition = "MEDIUMTEXT")
    private String resumeText;

    @Column(name = "jd_text", nullable = false, columnDefinition = "MEDIUMTEXT")
    private String jdText;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private InterviewStatus status;

    @Column(name = "answered_turn_count", nullable = false)
    private int answeredTurnCount;

    @Column(name = "max_turns", nullable = false)
    private int maxTurns = 10;

    @Version
    private Long version;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    protected InterviewSessionEntity() {
    }

    public InterviewSessionEntity(String sessionId, String resumeText, String jdText) {
        this.sessionId = sessionId;
        this.resumeText = resumeText;
        this.jdText = jdText;
        this.status = InterviewStatus.CREATED;
    }

    public Long getId() { return id; }
    public String getSessionId() { return sessionId; }
    public String getResumeText() { return resumeText; }
    public String getJdText() { return jdText; }
    public InterviewStatus getStatus() { return status; }
    public int getAnsweredTurnCount() { return answeredTurnCount; }
    public int getMaxTurns() { return maxTurns; }
    public Long getVersion() { return version; }
    public LocalDateTime getFinishedAt() { return finishedAt; }
    public void setStatus(InterviewStatus status) { this.status = status; }
    public void incrementAnsweredTurnCount() { this.answeredTurnCount++; }
    public void finish() { this.status = InterviewStatus.FINISHED; this.finishedAt = LocalDateTime.now(); }
}
