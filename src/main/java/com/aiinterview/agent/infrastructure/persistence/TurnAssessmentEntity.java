package com.aiinterview.agent.infrastructure.persistence;

import com.aiinterview.agent.interview.domain.FinalInterviewDecision;
import com.aiinterview.agent.interview.domain.ModelDecisionSuggestion;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "turn_assessment",
        uniqueConstraints = @UniqueConstraint(name = "uk_turn_assessment_question_turn", columnNames = "question_turn_id"))
public class TurnAssessmentEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "question_turn_id", nullable = false)
    private Long questionTurnId;

    private int correctness;
    private int depth;

    @Column(name = "project_evidence")
    private int projectEvidence;

    private int communication;

    @Column(name = "turn_score", nullable = false, precision = 4, scale = 2)
    private BigDecimal turnScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "model_suggestion", nullable = false)
    private ModelDecisionSuggestion modelSuggestion;

    @Enumerated(EnumType.STRING)
    @Column(name = "final_decision", nullable = false)
    private FinalInterviewDecision finalDecision;

    @Column(name = "next_question", columnDefinition = "TEXT")
    private String nextQuestion;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(name = "risk_tags_json", columnDefinition = "LONGTEXT")
    private String riskTagsJson;

    @Column(name = "raw_skill_tags_json", columnDefinition = "LONGTEXT")
    private String rawSkillTagsJson;

    @Column(name = "skill_ids_json", columnDefinition = "LONGTEXT")
    private String skillIdsJson;

    @Column(name = "valid_answer", nullable = false)
    private boolean validAnswer;

    protected TurnAssessmentEntity() {
    }

    public TurnAssessmentEntity(Long questionTurnId, int correctness, int depth, int projectEvidence,
                                int communication, BigDecimal turnScore,
                                ModelDecisionSuggestion modelSuggestion, FinalInterviewDecision finalDecision,
                                String nextQuestion, String reason, String riskTagsJson,
                                String rawSkillTagsJson, String skillIdsJson, boolean validAnswer) {
        this.questionTurnId = questionTurnId;
        this.correctness = correctness;
        this.depth = depth;
        this.projectEvidence = projectEvidence;
        this.communication = communication;
        this.turnScore = turnScore;
        this.modelSuggestion = modelSuggestion;
        this.finalDecision = finalDecision;
        this.nextQuestion = nextQuestion;
        this.reason = reason;
        this.riskTagsJson = riskTagsJson;
        this.rawSkillTagsJson = rawSkillTagsJson;
        this.skillIdsJson = skillIdsJson;
        this.validAnswer = validAnswer;
    }

    public Long getId() { return id; }
    public Long getQuestionTurnId() { return questionTurnId; }
    public int getCorrectness() { return correctness; }
    public int getDepth() { return depth; }
    public int getProjectEvidence() { return projectEvidence; }
    public int getCommunication() { return communication; }
    public BigDecimal getTurnScore() { return turnScore; }
    public ModelDecisionSuggestion getModelSuggestion() { return modelSuggestion; }
    public FinalInterviewDecision getFinalDecision() { return finalDecision; }
    public String getRiskTagsJson() { return riskTagsJson; }
    public String getSkillIdsJson() { return skillIdsJson; }
    public boolean isValidAnswer() { return validAnswer; }
}
