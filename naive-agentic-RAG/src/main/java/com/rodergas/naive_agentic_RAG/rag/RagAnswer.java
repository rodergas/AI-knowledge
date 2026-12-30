package com.rodergas.naive_agentic_RAG.rag;

import com.rodergas.naive_agentic_RAG.trace.Trace;

public record RagAnswer(String answer, Trace trace) {
}
