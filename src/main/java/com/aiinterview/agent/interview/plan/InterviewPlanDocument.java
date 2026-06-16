package com.aiinterview.agent.interview.plan;

import com.aiinterview.agent.skill.SkillId;

import java.util.List;
import java.util.Set;

public record InterviewPlanDocument(
        ResumeProfile resumeProfile,
        JobProfile jobProfile,
        Set<SkillId> requiredSkillSet,
        List<InterviewTopicPlan> topics,
        String planSummary
) {
    public InterviewPlanDocument {
        requiredSkillSet = requiredSkillSet == null ? Set.of() : Set.copyOf(requiredSkillSet);
        topics = topics == null ? List.of() : List.copyOf(topics);
        if (topics.size() < 4 || topics.size() > 6) {
            throw new IllegalArgumentException("Interview plan must contain 4 to 6 topics");
        }
        if (topics.stream().filter(InterviewTopicPlan::core).count() < 3) {
            throw new IllegalArgumentException("Interview plan must contain at least 3 core topics");
        }
        if (topics.stream().mapToInt(InterviewTopicPlan::weight).sum() != 100) {
            throw new IllegalArgumentException("Interview topic weights must total 100");
        }
        if (topics.stream().anyMatch(topic -> topic.topicId() == null || topic.topicId().isBlank()
                || topic.skillIds().isEmpty() || topic.difficulty() == null || topic.order() < 1)) {
            throw new IllegalArgumentException("Interview topics must satisfy the plan contract");
        }
    }
}
