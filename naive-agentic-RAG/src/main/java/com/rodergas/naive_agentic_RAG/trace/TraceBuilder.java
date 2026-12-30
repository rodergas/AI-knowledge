package com.rodergas.naive_agentic_RAG.trace;

import com.openai.models.chat.completions.ChatCompletion;
import com.rodergas.naive_agentic_RAG.search.SearchResult;

import java.util.ArrayList;
import java.util.List;

/** Accumulates searches, model calls and token usage while one question is answered. */
public class TraceBuilder {

    private final String question;
    private final String system;
    private final long start = System.nanoTime();
    private final List<Trace.SearchTrace> searches = new ArrayList<>();
    private int modelCalls;
    private long inputTokens;
    private long outputTokens;

    public TraceBuilder(String question, String system) {
        this.question = question;
        this.system = system;
    }

    public void search(String query, List<SearchResult> results) {
        searches.add(new Trace.SearchTrace(query, results.stream().map(SearchResult::id).toList()));
    }

    public void modelCall(ChatCompletion completion) {
        modelCalls++;
        completion.usage().ifPresent(u -> {
            inputTokens += u.promptTokens().orElse(0L);
            outputTokens += u.completionTokens().orElse(0L);
        });
    }

    public Trace finish(String answer) {
        long latencyMs = (System.nanoTime() - start) / 1_000_000;
        return new Trace(question, system, List.copyOf(searches), modelCalls,
                inputTokens, outputTokens, latencyMs, answer);
    }
}
