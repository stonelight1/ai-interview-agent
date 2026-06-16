package com.aiinterview.agent.assessment;

import com.aiinterview.agent.assessment.domain.DiagnosisLevel;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class RiskClassifier {

    public DiagnosisLevel classify(boolean covered, BigDecimal skillScore, int questionCount,
                                   BigDecimal projectEvidenceAverage, int riskTagCount,
                                   boolean hasLowCorrectness, boolean needsProjectEvidence,
                                   boolean depthInsufficient) {
        if (!covered) {
            return DiagnosisLevel.EVIDENCE_MISSING;
        }
        if (skillScore.compareTo(BigDecimal.valueOf(2.0)) < 0 || riskTagCount >= 2 && hasLowCorrectness) {
            return DiagnosisLevel.HIGH_RISK;
        }
        if (skillScore.compareTo(BigDecimal.valueOf(3.0)) < 0
                || riskTagCount == 1
                || needsProjectEvidence && projectEvidenceAverage.compareTo(BigDecimal.valueOf(3.0)) < 0) {
            return DiagnosisLevel.MEDIUM_RISK;
        }
        if (skillScore.compareTo(BigDecimal.valueOf(3.8)) < 0 || depthInsufficient) {
            return DiagnosisLevel.LOW_RISK;
        }
        if (skillScore.compareTo(BigDecimal.valueOf(4.0)) >= 0
                && questionCount >= 2
                && projectEvidenceAverage.compareTo(BigDecimal.valueOf(3.5)) >= 0) {
            return DiagnosisLevel.STRENGTH;
        }
        return DiagnosisLevel.PASS;
    }
}
