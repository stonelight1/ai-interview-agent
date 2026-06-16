package com.aiinterview.agent.interview.api;

import com.aiinterview.agent.interview.domain.InterviewStatus;

public record InterviewStateResult(
        String sessionId,
        InterviewStatus status,
        int answeredTurnCount,
        int maxTurns,
        QuestionView currentQuestion
) {
}
