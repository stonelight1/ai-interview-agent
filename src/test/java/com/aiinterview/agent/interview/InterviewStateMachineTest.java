package com.aiinterview.agent.interview;

import com.aiinterview.agent.interview.domain.FinalInterviewDecision;
import com.aiinterview.agent.interview.domain.ModelDecisionSuggestion;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InterviewStateMachineTest {

    private final InterviewStateMachine stateMachine = new InterviewStateMachine();

    @Test
    void tenthAssessedAnswerAlwaysReports() {
        assertThat(stateMachine.decide(context(10, 1, 0, 0, false, true,
                ModelDecisionSuggestion.FOLLOW_UP))).isEqualTo(FinalInterviewDecision.REPORTING);
    }

    @Test
    void uncoveredCoreTopicOverridesFollowUp() {
        assertThat(stateMachine.decide(context(1, 1, 0, 0, true, true,
                ModelDecisionSuggestion.FOLLOW_UP))).isEqualTo(FinalInterviewDecision.NEXT_TOPIC);
    }

    @Test
    void thirdQuestionForTopicForcesSwitch() {
        assertThat(stateMachine.decide(context(3, 3, 0, 0, false, true,
                ModelDecisionSuggestion.FOLLOW_UP))).isEqualTo(FinalInterviewDecision.NEXT_TOPIC);
    }

    private InterviewStateMachine.DecisionContext context(
            int answered, int topicQuestions, int low, int invalid, boolean uncovered,
            boolean valid, ModelDecisionSuggestion suggestion) {
        return new InterviewStateMachine.DecisionContext(
                answered, 10, topicQuestions, low, invalid, uncovered, valid, suggestion);
    }
}
