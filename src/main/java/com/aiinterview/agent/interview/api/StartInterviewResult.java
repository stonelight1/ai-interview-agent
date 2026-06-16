package com.aiinterview.agent.interview.api;

import com.aiinterview.agent.interview.domain.InterviewStatus;

public record StartInterviewResult(
        String sessionId,
        InterviewStatus status,
        int maxTurns,
        int answeredTurnCount,
        String planSummary,
        QuestionView firstQuestion
) {
}
