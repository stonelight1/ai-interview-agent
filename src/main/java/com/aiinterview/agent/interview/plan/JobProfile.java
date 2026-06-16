package com.aiinterview.agent.interview.plan;

import com.aiinterview.agent.skill.SkillId;

import java.util.List;

public record JobProfile(
        String role,
        List<SkillId> requiredSkillIds,
        List<SkillId> preferredSkillIds,
        List<String> responsibilities
) {
    public JobProfile {
        requiredSkillIds = requiredSkillIds == null ? List.of() : List.copyOf(requiredSkillIds);
        preferredSkillIds = preferredSkillIds == null ? List.of() : List.copyOf(preferredSkillIds);
        responsibilities = responsibilities == null ? List.of() : List.copyOf(responsibilities);
    }
}
