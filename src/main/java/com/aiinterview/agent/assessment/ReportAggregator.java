package com.aiinterview.agent.assessment;

import com.aiinterview.agent.assessment.domain.ConfidenceLevel;
import com.aiinterview.agent.assessment.domain.DiagnosisLevel;
import com.aiinterview.agent.assessment.domain.MatchLevel;
import com.aiinterview.agent.interview.plan.InterviewPlanDocument;
import com.aiinterview.agent.infrastructure.persistence.QuestionTurnEntity;
import com.aiinterview.agent.infrastructure.persistence.SkillAssessmentEntity;
import com.aiinterview.agent.infrastructure.persistence.TurnAssessmentEntity;
import com.aiinterview.agent.skill.SkillId;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Component
public class ReportAggregator {

    private final SkillCoverageCalculator coverageCalculator;
    private final RiskClassifier riskClassifier;
    private final MatchLevelCalculator matchLevelCalculator;
    private final ConfidenceCalculator confidenceCalculator;
    private final ObjectMapper objectMapper;

    public ReportAggregator(SkillCoverageCalculator coverageCalculator, RiskClassifier riskClassifier,
                            MatchLevelCalculator matchLevelCalculator, ConfidenceCalculator confidenceCalculator,
                            ObjectMapper objectMapper) {
        this.coverageCalculator = coverageCalculator;
        this.riskClassifier = riskClassifier;
        this.matchLevelCalculator = matchLevelCalculator;
        this.confidenceCalculator = confidenceCalculator;
        this.objectMapper = objectMapper;
    }

    public AggregatedReport aggregate(String sessionId, InterviewPlanDocument plan,
                                      List<QuestionTurnEntity> turns,
                                      List<TurnAssessmentEntity> assessments) {
        Set<SkillId> coveredSkills = turns.stream()
                .flatMap(turn -> readSkills(turn.getSkillIdsJson()).stream())
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(SkillId.class)));
        int coverage = coverageCalculator.calculate(plan.requiredSkillSet(), coveredSkills);
        BigDecimal average = assessments.stream().map(TurnAssessmentEntity::getTurnScore)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(Math.max(1, assessments.size())), 2, RoundingMode.HALF_UP);

        Map<SkillId, List<TurnAssessmentEntity>> bySkill = new EnumMap<>(SkillId.class);
        for (TurnAssessmentEntity assessment : assessments) {
            for (SkillId skill : readSkills(assessment.getSkillIdsJson())) {
                bySkill.computeIfAbsent(skill, ignored -> new ArrayList<>()).add(assessment);
            }
        }

        Set<SkillId> allSkills = EnumSet.noneOf(SkillId.class);
        allSkills.addAll(plan.requiredSkillSet());
        allSkills.addAll(bySkill.keySet());
        List<SkillResult> skillResults = new ArrayList<>();
        List<SkillAssessmentEntity> entities = new ArrayList<>();
        for (SkillId skill : allSkills) {
            List<TurnAssessmentEntity> skillAssessments = bySkill.getOrDefault(skill, List.of());
            boolean covered = coveredSkills.contains(skill);
            BigDecimal score = averageScore(skillAssessments);
            BigDecimal projectAverage = averageProjectEvidence(skillAssessments);
            int riskTags = (int) skillAssessments.stream()
                    .filter(item -> item.getRiskTagsJson() != null && !"[]".equals(item.getRiskTagsJson()))
                    .count();
            boolean depthInsufficient = skillAssessments.stream().anyMatch(item -> item.getDepth() < 3);
            DiagnosisLevel diagnosis = riskClassifier.classify(
                    covered, score == null ? BigDecimal.ZERO : score, skillAssessments.size(),
                    projectAverage, riskTags, needsProjectEvidence(skill), depthInsufficient);
            String level = skillLevel(score);
            SkillResult result = new SkillResult(skill, score, level, diagnosis, skillAssessments.size());
            skillResults.add(result);
            entities.add(new SkillAssessmentEntity(sessionId, skill, score, level, diagnosis,
                    "基于 " + skillAssessments.size() + " 轮回答", "[]"));
        }

        long highRisks = skillResults.stream().filter(r -> r.diagnosis() == DiagnosisLevel.HIGH_RISK).count();
        long evidenceMissing = skillResults.stream()
                .filter(r -> r.diagnosis() == DiagnosisLevel.EVIDENCE_MISSING).count();
        int requiredMissing = (int) plan.jobProfile().requiredSkillIds().stream()
                .filter(skill -> !coveredSkills.contains(skill)).count();
        MatchLevel matchLevel = matchLevelCalculator.calculate(
                average, coverage, (int) highRisks, (int) evidenceMissing, requiredMissing);
        double validRatio = assessments.isEmpty() ? 0
                : assessments.stream().filter(TurnAssessmentEntity::isValidAnswer).count() / (double) assessments.size();
        ConfidenceLevel confidence = confidenceCalculator.calculate(
                assessments.size(), coverage, validRatio, 0, (int) evidenceMissing);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("skills", skillResults);
        details.put("coveredSkills", coveredSkills);
        details.put("requiredSkills", plan.requiredSkillSet());
        details.put("highRiskCount", highRisks);
        details.put("evidenceMissingCount", evidenceMissing);
        details.put("validAnswerRatio", validRatio);
        return new AggregatedReport(average, coverage, answerQuality(average),
                matchLevel, confidence, skillResults, entities, details);
    }

    private BigDecimal averageScore(List<TurnAssessmentEntity> values) {
        if (values.isEmpty()) {
            return null;
        }
        return values.stream().map(TurnAssessmentEntity::getTurnScore).reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(values.size()), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal averageProjectEvidence(List<TurnAssessmentEntity> values) {
        if (values.isEmpty()) {
            return BigDecimal.ZERO;
        }
        return values.stream().map(item -> BigDecimal.valueOf(item.getProjectEvidence()))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(values.size()), 2, RoundingMode.HALF_UP);
    }

    private boolean needsProjectEvidence(SkillId skill) {
        return skill == SkillId.PROJECT_EXPERIENCE || skill == SkillId.SYSTEM_DESIGN
                || skill == SkillId.PERFORMANCE_OPTIMIZATION || skill == SkillId.TROUBLESHOOTING;
    }

    private String skillLevel(BigDecimal score) {
        if (score == null) return "NOT_COVERED";
        if (score.compareTo(BigDecimal.valueOf(4.5)) >= 0) return "EXCELLENT";
        if (score.compareTo(BigDecimal.valueOf(3.8)) >= 0) return "GOOD";
        if (score.compareTo(BigDecimal.valueOf(3.0)) >= 0) return "PASS";
        if (score.compareTo(BigDecimal.valueOf(2.0)) >= 0) return "WEAK";
        return "RISK";
    }

    private String answerQuality(BigDecimal average) {
        if (average.compareTo(BigDecimal.valueOf(4.5)) >= 0) return "优秀";
        if (average.compareTo(BigDecimal.valueOf(3.8)) >= 0) return "良好";
        if (average.compareTo(BigDecimal.valueOf(3.0)) >= 0) return "合格";
        if (average.compareTo(BigDecimal.valueOf(2.0)) >= 0) return "较弱";
        return "高风险";
    }

    private Set<SkillId> readSkills(String json) {
        if (json == null || json.isBlank()) {
            return EnumSet.noneOf(SkillId.class);
        }
        try {
            List<SkillId> values = objectMapper.readValue(json, new TypeReference<>() {});
            return values.isEmpty() ? EnumSet.noneOf(SkillId.class) : EnumSet.copyOf(values);
        } catch (Exception exception) {
            throw new IllegalStateException("Invalid skill ID JSON", exception);
        }
    }

    public record SkillResult(
            SkillId skillId,
            BigDecimal score,
            String level,
            DiagnosisLevel diagnosis,
            int questionCount
    ) {
    }

    public record AggregatedReport(
            BigDecimal averageTurnScore,
            int skillCoverage,
            String answerQualityLevel,
            MatchLevel matchLevel,
            ConfidenceLevel confidenceLevel,
            List<SkillResult> skillResults,
            List<SkillAssessmentEntity> entities,
            Map<String, Object> details
    ) {
    }
}
