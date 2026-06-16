package com.aiinterview.agent.interview.plan;

import com.aiinterview.agent.skill.SkillId;

import java.util.List;

public record ProjectProfile(String name, String domain, List<SkillId> skillIds) {
    public ProjectProfile {
        skillIds = skillIds == null ? List.of() : List.copyOf(skillIds);
    }
}
