package com.aiinterview.agent.model;

import com.aiinterview.agent.interview.domain.ModelDecisionSuggestion;

import java.util.List;

public record AnswerAssessmentResult(
        int correctness,
        int depth,
        int projectEvidence,
        int communication,
        ModelDecisionSuggestion modelSuggestion,
        String nextQuestion,
        String reason,
        List<String> riskTags,
        List<String> skillTags,
        boolean validAnswer
) {
    public AnswerAssessmentResult {
        riskTags = riskTags == null ? List.of() : List.copyOf(riskTags);
        skillTags = skillTags == null ? List.of() : List.copyOf(skillTags);
    }
}
