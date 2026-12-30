package com.rodergas.naive_agentic_RAG.search;

import java.util.List;

@FunctionalInterface
public interface Searcher {

    /** Returns the k chunks most similar to the query, best first. */
    List<SearchResult> search(String query, int k);
}
