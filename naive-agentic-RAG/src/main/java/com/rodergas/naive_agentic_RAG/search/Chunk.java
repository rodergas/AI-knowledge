package com.rodergas.naive_agentic_RAG.search;

/** One corpus document = one chunk. */
public record Chunk(String id, String title, String source, String date, String text) {

    /** Text sent to the embedding model. */
    public String embeddingInput() {
        return title + "\n\n" + text;
    }
}
