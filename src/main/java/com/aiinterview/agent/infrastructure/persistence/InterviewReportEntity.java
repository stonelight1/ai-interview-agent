package com.aiinterview.agent.infrastructure.persistence;

import com.aiinterview.agent.assessment.domain.ConfidenceLevel;
import com.aiinterview.agent.assessment.domain.MatchLevel;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "interview_report")
public class InterviewReportEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, unique = true, length = 64)
    private String sessionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_level", nullable = false)
    private MatchLevel matchLevel;

    @Column(name = "skill_coverage", nullable = false)
    private int skillCoverage;

    @Column(name = "answer_quality_level", nullable = false)
    private String answerQualityLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "confidence_level", nullable = false)
    private ConfidenceLevel confidenceLevel;

    @Column(name = "avg_turn_score", nullable = false, precision = 4, scale = 2)
    private BigDecimal avgTurnScore;

    @Column(name = "high_risks_json", columnDefinition = "LONGTEXT")
    private String highRisksJson;
    @Column(name = "medium_risks_json", columnDefinition = "LONGTEXT")
    private String mediumRisksJson;
    @Column(name = "low_risks_json", columnDefinition = "LONGTEXT")
    private String lowRisksJson;
    @Column(name = "evidence_missing_json", columnDefinition = "LONGTEXT")
    private String evidenceMissingJson;
    @Column(name = "strengths_json", columnDefinition = "LONGTEXT")
    private String strengthsJson;
    @Column(name = "suggestions_json", columnDefinition = "LONGTEXT")
    private String suggestionsJson;
    @Column(columnDefinition = "TEXT")
    private String summary;
    @Column(name = "report_json", columnDefinition = "LONGTEXT")
    private String reportJson;

    protected InterviewReportEntity() {
    }

    public InterviewReportEntity(String sessionId, MatchLevel matchLevel, int skillCoverage,
                                 String answerQualityLevel, ConfidenceLevel confidenceLevel,
                                 BigDecimal avgTurnScore, String highRisksJson, String mediumRisksJson,
                                 String lowRisksJson, String evidenceMissingJson, String strengthsJson,
                                 String suggestionsJson, String summary, String reportJson) {
        this.sessionId = sessionId;
        this.matchLevel = matchLevel;
        this.skillCoverage = skillCoverage;
        this.answerQualityLevel = answerQualityLevel;
        this.confidenceLevel = confidenceLevel;
        this.avgTurnScore = avgTurnScore;
        this.highRisksJson = highRisksJson;
        this.mediumRisksJson = mediumRisksJson;
        this.lowRisksJson = lowRisksJson;
        this.evidenceMissingJson = evidenceMissingJson;
        this.strengthsJson = strengthsJson;
        this.suggestionsJson = suggestionsJson;
        this.summary = summary;
        this.reportJson = reportJson;
    }

    public String getSessionId() { return sessionId; }
    public MatchLevel getMatchLevel() { return matchLevel; }
    public int getSkillCoverage() { return skillCoverage; }
    public String getAnswerQualityLevel() { return answerQualityLevel; }
    public ConfidenceLevel getConfidenceLevel() { return confidenceLevel; }
    public BigDecimal getAvgTurnScore() { return avgTurnScore; }
    public String getSummary() { return summary; }
    public String getReportJson() { return reportJson; }
}
