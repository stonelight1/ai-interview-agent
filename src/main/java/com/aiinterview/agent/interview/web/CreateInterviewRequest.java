package com.aiinterview.agent.interview.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateInterviewRequest(
        @NotBlank @Size(min = 100, max = 20000) String resumeText,
        @NotBlank @Size(min = 50, max = 10000) String jdText
) {
}
