package com.rodergas.naive_agentic_RAG.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

@ConfigurationProperties("rag")
public record RagProperties(
        String baseUrl,
        String apiKey,
        String chatModel,
        String embeddingModel,
        Resource corpus,
        String outputDir,
        String indexPath,
        String tracesPath,
        String reportPath,
        int runs,
        int naiveK,
        int agentToolK,
        int agentMaxIterations,
        boolean runnerEnabled) {
}
