package com.rodergas.naive_agentic_RAG.rag;

import com.rodergas.naive_agentic_RAG.search.SearchResult;

import java.util.List;
import java.util.stream.Collectors;

/** Renders retrieved chunks as plain text for the model, keeping each chunk's id. */
final class ContextFormatter {

    private ContextFormatter() {}

    static String format(List<SearchResult> results) {
        if (results.isEmpty()) return "(no documents found)";
        return results.stream()
                .map(r -> "[%s] %s (source: %s, date: %s)%n%s".formatted(
                        r.id(), r.title(), r.source(), r.date(), r.text()))
                .collect(Collectors.joining("\n\n"));
    }
}
