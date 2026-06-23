package com.aiinterview.agent.infrastructure.persistence;

import com.aiinterview.agent.assessment.domain.DiagnosisLevel;
import com.aiinterview.agent.skill.SkillId;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "skill_assessment",
        uniqueConstraints = @UniqueConstraint(name = "uk_skill_assessment_session_skill",
                columnNames = {"session_id", "skill_id"}))
public class SkillAssessmentEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, length = 64)
    private String sessionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "skill_id", nullable = false, length = 64)
    private SkillId skillId;

    @Column(name = "skill_name", nullable = false, length = 128)
    private String skillName;

    @Column(precision = 4, scale = 2)
    private BigDecimal score;

    @Column(nullable = false, length = 32)
    private String level;

    @Enumerated(EnumType.STRING)
    @Column(name = "diagnosis_level", nullable = false, length = 32)
    private DiagnosisLevel diagnosisLevel;

    @Column(columnDefinition = "TEXT")
    private String evidence;

    @Column(name = "weakness_json", columnDefinition = "LONGTEXT")
    private String weaknessJson;

    protected SkillAssessmentEntity() {
    }

    public SkillAssessmentEntity(String sessionId, SkillId skillId, BigDecimal score, String level,
                                 DiagnosisLevel diagnosisLevel, String evidence, String weaknessJson) {
        this.sessionId = sessionId;
        this.skillId = skillId;
        this.skillName = skillId.name();
        this.score = score;
        this.level = level;
        this.diagnosisLevel = diagnosisLevel;
        this.evidence = evidence;
        this.weaknessJson = weaknessJson;
    }

    public String getSessionId() { return sessionId; }
    public SkillId getSkillId() { return skillId; }
    public BigDecimal getScore() { return score; }
    public DiagnosisLevel getDiagnosisLevel() { return diagnosisLevel; }
}
