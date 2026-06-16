package com.aiinterview.agent.assessment;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class AssessmentScoreCalculator {

    public BigDecimal calculate(int correctness, int depth, int projectEvidence, int communication) {
        validate(correctness);
        validate(depth);
        validate(projectEvidence);
        validate(communication);
        return BigDecimal.valueOf(correctness).multiply(BigDecimal.valueOf(0.40))
                .add(BigDecimal.valueOf(depth).multiply(BigDecimal.valueOf(0.30)))
                .add(BigDecimal.valueOf(projectEvidence).multiply(BigDecimal.valueOf(0.20)))
                .add(BigDecimal.valueOf(communication).multiply(BigDecimal.valueOf(0.10)))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private void validate(int score) {
        if (score < 1 || score > 5) {
            throw new IllegalArgumentException("Assessment score must be between 1 and 5");
        }
    }
}
