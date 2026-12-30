package com.rodergas.naive_agentic_RAG.trace;

import java.util.List;

/** One trace per question, written to traces.json. */
public record Trace(
        String question,
        String system,
        List<SearchTrace> searches,
        int modelCalls,
        long inputTokens,
        long outputTokens,
        long latencyMs,
        String answer) {

    public record SearchTrace(String query, List<String> ids) {}
}
