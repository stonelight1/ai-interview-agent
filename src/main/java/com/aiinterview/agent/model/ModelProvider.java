package com.aiinterview.agent.model;

public interface ModelProvider {
    <T> T generateJson(ModelRequest request, Class<T> responseType);
    String generateText(ModelRequest request);
}
