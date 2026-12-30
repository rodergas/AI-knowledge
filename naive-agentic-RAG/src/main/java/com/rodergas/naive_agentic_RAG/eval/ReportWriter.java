package com.rodergas.naive_agentic_RAG.eval;

import com.rodergas.naive_agentic_RAG.trace.Trace;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Aggregates the traces of several runs into a Markdown table: one row per question and system. */
public final class ReportWriter {

    private ReportWriter() {}

    public static void write(Path path, String chatModel, int runs,
                             List<EvalQuestion> questions, List<Trace> traces) {
        Map<String, List<Trace>> byKey = traces.stream()
                .collect(Collectors.groupingBy(t -> t.question() + "\u0000" + t.system()));

        List<String> lines = new ArrayList<>();
        lines.add("# Naive RAG vs agentic RAG – Forja Fitness");
        lines.add("");
        lines.add("Model: `%s` · %d runs per question and system · generated from `traces.json`."
                .formatted(chatModel, runs));
        lines.add("");
        lines.add("## Results");
        lines.add("");
        lines.add("| Question | Type | System | Searches (min–max) | Model calls (avg) "
                + "| Total tokens (avg/run) | Latency (avg) | Correct |");
        lines.add("|---|---|---|---|---|---|---|---|");

        for (EvalQuestion q : questions) {
            for (String system : List.of("naive", "agentic")) {
                List<Trace> ts = byKey.getOrDefault(q.question() + "\u0000" + system, List.of());
                if (ts.isEmpty()) continue;
                IntSummaryStatistics searches = ts.stream().mapToInt(t -> t.searches().size()).summaryStatistics();
                double calls = ts.stream().mapToInt(Trace::modelCalls).average().orElse(0);
                double tokens = ts.stream().mapToLong(t -> t.inputTokens() + t.outputTokens()).average().orElse(0);
                double latency = ts.stream().mapToLong(Trace::latencyMs).average().orElse(0) / 1000.0;
                long correct = ts.stream().filter(t -> q.isCorrect(t.answer())).count();
                lines.add(String.format(Locale.ROOT, "| %s | %s | %s | %s | %.1f | %,.0f | %.2f s | %d/%d |",
                        q.question(), q.type(), system,
                        searches.getMin() == searches.getMax()
                                ? String.valueOf(searches.getMin())
                                : searches.getMin() + "–" + searches.getMax(),
                        calls, tokens, latency, correct, ts.size()));
            }
        }

        lines.add("");
        lines.add("## Correctness criteria (automatic, checked on each answer)");
        lines.add("");
        for (EvalQuestion q : questions) {
            lines.add("- **%s** – %s.".formatted(q.question(), q.criterion()));
        }
        lines.add("");

        try {
            Files.write(path, lines);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
