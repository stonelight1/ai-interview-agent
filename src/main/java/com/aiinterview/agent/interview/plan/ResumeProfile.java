package com.aiinterview.agent.interview.plan;

import com.aiinterview.agent.skill.SkillId;

import java.util.List;

public record ResumeProfile(
        Integer yearsOfExperience,
        String targetRole,
        List<SkillId> skillIds,
        List<ProjectProfile> projects
) {
    public ResumeProfile {
        skillIds = skillIds == null ? List.of() : List.copyOf(skillIds);
        projects = projects == null ? List.of() : List.copyOf(projects);
    }
}
