package com.aiinterview.agent.interview.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitAnswerRequest(
        @NotBlank @Size(min = 1, max = 10000) String answer,
        @NotBlank @Size(max = 128) String clientRequestId
) {
}
