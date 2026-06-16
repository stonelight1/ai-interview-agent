package com.aiinterview.agent.interview;

import com.aiinterview.agent.interview.api.InterviewReportResult;
import com.aiinterview.agent.interview.api.InterviewStateResult;
import com.aiinterview.agent.interview.api.StartInterviewResult;
import com.aiinterview.agent.interview.api.SubmitAnswerResult;

public interface InterviewEngine {
    StartInterviewResult startInterview(String resumeText, String jdText);
    SubmitAnswerResult submitAnswer(String sessionId, String answer, String clientRequestId);
    InterviewStateResult getState(String sessionId);
    InterviewReportResult generateReport(String sessionId);
    InterviewReportResult getReport(String sessionId);
}
