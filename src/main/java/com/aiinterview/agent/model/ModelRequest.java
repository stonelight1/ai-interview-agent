package com.aiinterview.agent.model;

import java.util.Map;

public record ModelRequest(
        ModelPurpose purpose,
        String systemPrompt,
        String userPrompt,
        Map<String, Object> variables,
        Integer timeoutSeconds,
        String sessionId
) {
    public ModelRequest {
        variables = variables == null ? Map.of() : Map.copyOf(variables);
    }
}
