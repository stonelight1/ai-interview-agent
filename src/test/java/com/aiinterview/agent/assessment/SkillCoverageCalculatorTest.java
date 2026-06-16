package com.aiinterview.agent.assessment;

import com.aiinterview.agent.skill.SkillId;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SkillCoverageCalculatorTest {

    private final SkillCoverageCalculator calculator = new SkillCoverageCalculator();

    @Test
    void onlyCountsIntersectionWithRequiredSkills() {
        int coverage = calculator.calculate(
                Set.of(SkillId.JAVA, SkillId.MYSQL),
                Set.of(SkillId.JAVA, SkillId.REDIS, SkillId.KAFKA));
        assertThat(coverage).isEqualTo(50);
    }
}
