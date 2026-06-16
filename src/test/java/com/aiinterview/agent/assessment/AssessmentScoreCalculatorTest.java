package com.aiinterview.agent.assessment;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class AssessmentScoreCalculatorTest {

    private final AssessmentScoreCalculator calculator = new AssessmentScoreCalculator();

    @Test
    void calculatesWeightedScore() {
        assertThat(calculator.calculate(5, 4, 3, 2)).isEqualByComparingTo(new BigDecimal("4.00"));
    }
}
