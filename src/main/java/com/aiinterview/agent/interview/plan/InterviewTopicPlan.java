package com.aiinterview.agent.interview.plan;

import com.aiinterview.agent.interview.domain.DifficultyLevel;
import com.aiinterview.agent.skill.SkillId;

import java.util.List;

public record InterviewTopicPlan(
        String topicId,
        String name,
        boolean core,
        int weight,
        DifficultyLevel difficulty,
        List<SkillId> skillIds,
        int order
) {
    public InterviewTopicPlan {
        skillIds = skillIds == null ? List.of() : List.copyOf(skillIds);
    }
}
