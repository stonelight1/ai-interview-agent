package com.aiinterview.agent.interview.api;

import com.aiinterview.agent.assessment.domain.ConfidenceLevel;
import com.aiinterview.agent.assessment.domain.MatchLevel;
import com.aiinterview.agent.interview.domain.InterviewStatus;

import java.math.BigDecimal;
import java.util.Map;

public record InterviewReportResult(
        String sessionId,
        InterviewStatus status,
        MatchLevel matchLevel,
        int skillCoverage,
        String answerQualityLevel,
        ConfidenceLevel confidenceLevel,
        BigDecimal averageTurnScore,
        String summary,
        Map<String, Object> details
) {
}
