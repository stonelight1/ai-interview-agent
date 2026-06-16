package com.aiinterview.agent.assessment;

import com.aiinterview.agent.assessment.domain.MatchLevel;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class MatchLevelCalculator {

    public MatchLevel calculate(BigDecimal average, int coverage, int highRisks,
                                int evidenceMissing, int requiredSkillMissing) {
        if (average.compareTo(BigDecimal.valueOf(4.0)) >= 0 && coverage >= 80
                && highRisks == 0 && requiredSkillMissing == 0 && evidenceMissing <= 1) {
            return MatchLevel.HIGH;
        }
        if (average.compareTo(BigDecimal.valueOf(3.5)) >= 0 && coverage >= 70
                && highRisks <= 1 && evidenceMissing <= 2) {
            return MatchLevel.MEDIUM_HIGH;
        }
        if (average.compareTo(BigDecimal.valueOf(3.0)) >= 0 && coverage >= 60 && highRisks <= 2) {
            return MatchLevel.MEDIUM;
        }
        return MatchLevel.LOW;
    }
}
