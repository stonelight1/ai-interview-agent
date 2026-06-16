package com.aiinterview.agent.interview;

import com.aiinterview.agent.interview.domain.FinalInterviewDecision;
import com.aiinterview.agent.interview.domain.ModelDecisionSuggestion;
import org.springframework.stereotype.Component;

@Component
public class InterviewStateMachine {

    public FinalInterviewDecision decide(DecisionContext context) {
        if (context.answeredTurnCount() >= context.maxTurns()) {
            return FinalInterviewDecision.REPORTING;
        }
        if (context.currentTopicQuestionCount() >= 3) {
            return FinalInterviewDecision.NEXT_TOPIC;
        }
        if (context.consecutiveLowScoreCount() >= 2) {
            return FinalInterviewDecision.NEXT_TOPIC;
        }
        if (!context.validAnswer()) {
            return context.consecutiveInvalidAnswerCount() >= 2
                    ? FinalInterviewDecision.NEXT_TOPIC
                    : FinalInterviewDecision.FOLLOW_UP;
        }
        if (context.hasUncoveredCoreTopic() && context.currentTopicQuestionCount() >= 1) {
            return FinalInterviewDecision.NEXT_TOPIC;
        }
        if (context.modelSuggestion() == ModelDecisionSuggestion.FOLLOW_UP) {
            return FinalInterviewDecision.FOLLOW_UP;
        }
        return FinalInterviewDecision.NEXT_TOPIC;
    }

    public record DecisionContext(
            int answeredTurnCount,
            int maxTurns,
            int currentTopicQuestionCount,
            int consecutiveLowScoreCount,
            int consecutiveInvalidAnswerCount,
            boolean hasUncoveredCoreTopic,
            boolean validAnswer,
            ModelDecisionSuggestion modelSuggestion
    ) {
    }
}
