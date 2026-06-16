package com.aiinterview.agent.interview;

public class ContentSafetyRejectedException extends RuntimeException {
    public ContentSafetyRejectedException(String message) {
        super(message);
    }
}
