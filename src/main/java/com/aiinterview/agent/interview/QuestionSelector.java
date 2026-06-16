package com.aiinterview.agent.interview;

import com.aiinterview.agent.interview.domain.FinalInterviewDecision;
import com.aiinterview.agent.interview.plan.InterviewPlanDocument;
import com.aiinterview.agent.interview.plan.InterviewTopicPlan;
import com.aiinterview.agent.infrastructure.persistence.QuestionTurnEntity;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class QuestionSelector {

    public InterviewTopicPlan select(InterviewPlanDocument plan, List<QuestionTurnEntity> turns,
                                     String currentTopicId, FinalInterviewDecision decision) {
        Map<String, Long> counts = turns.stream()
                .collect(Collectors.groupingBy(QuestionTurnEntity::getTopicId, Collectors.counting()));
        Map<String, InterviewTopicPlan> topicsById = plan.topics().stream()
                .collect(Collectors.toMap(InterviewTopicPlan::topicId, Function.identity()));

        if (decision == FinalInterviewDecision.FOLLOW_UP && currentTopicId != null) {
            return topicsById.get(currentTopicId);
        }

        return plan.topics().stream()
                .filter(InterviewTopicPlan::core)
                .filter(topic -> counts.getOrDefault(topic.topicId(), 0L) == 0)
                .min(Comparator.comparingInt(InterviewTopicPlan::order))
                .orElseGet(() -> plan.topics().stream()
                        .min(Comparator.<InterviewTopicPlan>comparingLong(
                                        topic -> counts.getOrDefault(topic.topicId(), 0L))
                                .thenComparing(InterviewTopicPlan::core, Comparator.reverseOrder())
                                .thenComparingInt(InterviewTopicPlan::order))
                        .orElseThrow());
    }
}
