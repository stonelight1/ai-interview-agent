package com.aiinterview.agent.assessment;

import com.aiinterview.agent.assessment.domain.DiagnosisLevel;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class RiskClassifierTest {

    private final RiskClassifier classifier = new RiskClassifier();

    @Test
    void missingEvidenceIsNotHighRisk() {
        assertThat(classifier.classify(false, BigDecimal.ZERO, 0, BigDecimal.ZERO,
                0, false, false, false))
                .isEqualTo(DiagnosisLevel.EVIDENCE_MISSING);
    }

    @Test
    void goodSingleAnswerIsPassRatherThanStrength() {
        assertThat(classifier.classify(true, new BigDecimal("4.20"), 1,
                new BigDecimal("4.00"), 0, false, false, false))
                .isEqualTo(DiagnosisLevel.PASS);
    }

    @Test
    void repeatedGoodAnswersCanBeStrength() {
        assertThat(classifier.classify(true, new BigDecimal("4.20"), 2,
                new BigDecimal("4.00"), 0, false, false, false))
                .isEqualTo(DiagnosisLevel.STRENGTH);
    }

    @Test
    void repeatedRiskTagsNeedLowCorrectnessForHighRisk() {
        assertThat(classifier.classify(true, new BigDecimal("3.80"), 2,
                new BigDecimal("4.00"), 2, false, false, false))
                .isEqualTo(DiagnosisLevel.PASS);
        assertThat(classifier.classify(true, new BigDecimal("3.80"), 2,
                new BigDecimal("4.00"), 2, true, false, false))
                .isEqualTo(DiagnosisLevel.HIGH_RISK);
    }
}
