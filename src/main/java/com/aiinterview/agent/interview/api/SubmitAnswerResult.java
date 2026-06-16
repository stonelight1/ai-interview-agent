package com.aiinterview.agent.interview.api;

import com.aiinterview.agent.interview.domain.InterviewStatus;

public record SubmitAnswerResult(
        String sessionId,
        InterviewStatus status,
        int answeredTurnCount,
        int maxTurns,
        QuestionView nextQuestion,
        boolean finished,
        String message
) {
}
