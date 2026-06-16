package com.aiinterview.agent.model;

import com.aiinterview.agent.skill.SkillId;

import java.util.List;

public record GeneratedQuestion(
        String topicId,
        String topic,
        String question,
        List<SkillId> skillIds
) {
    public GeneratedQuestion {
        skillIds = skillIds == null ? List.of() : List.copyOf(skillIds);
    }
}
