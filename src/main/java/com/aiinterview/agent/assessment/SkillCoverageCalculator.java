package com.aiinterview.agent.assessment;

import com.aiinterview.agent.skill.SkillId;
import org.springframework.stereotype.Component;

import java.math.RoundingMode;
import java.util.HashSet;
import java.util.Set;

@Component
public class SkillCoverageCalculator {

    public int calculate(Set<SkillId> requiredSkills, Set<SkillId> coveredSkills) {
        if (requiredSkills == null || requiredSkills.isEmpty()) {
            return 0;
        }
        Set<SkillId> intersection = new HashSet<>(coveredSkills == null ? Set.of() : coveredSkills);
        intersection.retainAll(requiredSkills);
        return java.math.BigDecimal.valueOf(intersection.size() * 100L)
                .divide(java.math.BigDecimal.valueOf(requiredSkills.size()), 0, RoundingMode.HALF_UP)
                .intValue();
    }
}
