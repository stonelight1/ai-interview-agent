package com.aiinterview.agent.interview.web;

import com.aiinterview.agent.interview.InterviewEngine;
import com.aiinterview.agent.interview.api.InterviewReportResult;
import com.aiinterview.agent.interview.api.InterviewStateResult;
import com.aiinterview.agent.interview.api.StartInterviewResult;
import com.aiinterview.agent.interview.api.SubmitAnswerResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/interviews")
public class InterviewController {

    private final InterviewEngine interviewEngine;

    public InterviewController(InterviewEngine interviewEngine) {
        this.interviewEngine = interviewEngine;
    }

    @PostMapping
    public StartInterviewResult create(@Valid @RequestBody CreateInterviewRequest request) {
        return interviewEngine.startInterview(request.resumeText(), request.jdText());
    }

    @PostMapping("/{sessionId}/turns")
    public SubmitAnswerResult submit(
            @PathVariable String sessionId,
            @Valid @RequestBody SubmitAnswerRequest request) {
        return interviewEngine.submitAnswer(sessionId, request.answer(), request.clientRequestId());
    }

    @GetMapping("/{sessionId}")
    public InterviewStateResult state(@PathVariable String sessionId) {
        return interviewEngine.getState(sessionId);
    }

    @PostMapping("/{sessionId}/report")
    public InterviewReportResult generateReport(@PathVariable String sessionId) {
        return interviewEngine.generateReport(sessionId);
    }

    @PostMapping("/{sessionId}/report/retry")
    public InterviewReportResult retryReport(@PathVariable String sessionId) {
        return interviewEngine.generateReport(sessionId);
    }

    @GetMapping("/{sessionId}/report")
    public InterviewReportResult report(@PathVariable String sessionId) {
        return interviewEngine.getReport(sessionId);
    }
}
