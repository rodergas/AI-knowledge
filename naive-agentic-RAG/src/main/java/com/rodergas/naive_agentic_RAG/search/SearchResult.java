package com.rodergas.naive_agentic_RAG.search;

/** A retrieved chunk with its cosine similarity to the query (higher is better). */
public record SearchResult(String id, String title, String source, String date, String text, double similarity) {

    static SearchResult of(Chunk c, double similarity) {
        return new SearchResult(c.id(), c.title(), c.source(), c.date(), c.text(), similarity);
    }
}
