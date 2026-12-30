package com.rodergas.naive_agentic_RAG.eval;

import com.rodergas.naive_agentic_RAG.trace.Trace;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportWriterTest {

    private static final EvalQuestion CAPACITY = EvalQuestion.DEFAULT.getFirst();

    private static Trace trace(String system, int searches, int calls, long ms, String answer) {
        List<Trace.SearchTrace> s = java.util.stream.IntStream.range(0, searches)
                .mapToObj(i -> new Trace.SearchTrace("q" + i, List.of("forja-001", "forja-002")))
                .toList();
        return new Trace(CAPACITY.question(), system, s, calls, 1000, 100, ms, answer);
    }

    @Test
    void capacityCheck() {
        assertTrue(CAPACITY.isCorrect("The class is capped at 18 participants [forja-003]."));
        assertFalse(CAPACITY.isCorrect("The studio has 24 bikes, so 24 people fit."));
        assertFalse(CAPACITY.isCorrect("I don't have that information."));
    }

    @Test
    void aggregatesOneRowPerQuestionAndSystem(@TempDir Path dir) throws Exception {
        Path out = dir.resolve("results.md");
        List<Trace> traces = List.of(
                trace("naive", 1, 1, 1000, "24 people fit"),
                trace("naive", 1, 1, 2000, "24 people fit"),
                trace("naive", 1, 1, 3000, "I don't know"),
                trace("agentic", 2, 3, 4000, "18 participants"),
                trace("agentic", 3, 4, 5000, "18 participants"),
                trace("agentic", 2, 3, 6000, "18 participants"));

        ReportWriter.write(out, "test-model", 3, List.of(CAPACITY), traces);
        String md = Files.readString(out);

        assertTrue(md.contains("| naive | 1 | 1.0 | 1,100 | 2.00 s | 0/3 |"), md);
        assertTrue(md.contains("| agentic | 2–3 | 3.3 | 1,100 | 5.00 s | 3/3 |"), md);
    }
}
