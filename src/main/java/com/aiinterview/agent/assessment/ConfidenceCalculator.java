package com.aiinterview.agent.assessment;

import com.aiinterview.agent.assessment.domain.ConfidenceLevel;
import org.springframework.stereotype.Component;

@Component
public class ConfidenceCalculator {

    public ConfidenceLevel calculate(int answeredTurns, int coverage, double validAnswerRatio,
                                     int modelFailureCount, int evidenceMissing) {
        if (answeredTurns == 10 && coverage >= 75 && validAnswerRatio >= 0.8
                && modelFailureCount == 0 && evidenceMissing <= 1) {
            return ConfidenceLevel.HIGH;
        }
        if (answeredTurns >= 6 && coverage >= 50 && validAnswerRatio >= 0.6 && modelFailureCount <= 1) {
            return ConfidenceLevel.MEDIUM;
        }
        return ConfidenceLevel.LOW;
    }
}
