package com.rodergas.naive_agentic_RAG.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

@Configuration
@EnableConfigurationProperties(RagProperties.class)
public class OpenAiConfig {

    /** Lazy so the context can start (e.g. in tests) without credentials. */
    @Bean
    @Lazy
    public OpenAIClient openAIClient(RagProperties props) {
        OpenAIOkHttpClient.Builder builder = OpenAIOkHttpClient.builder().apiKey(props.apiKey());
        if (props.baseUrl() != null && !props.baseUrl().isBlank()) {
            builder.baseUrl(props.baseUrl());
        }
        return builder.build();
    }

    @Bean
    public ObjectMapper ragObjectMapper() {
        return new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    }
}
