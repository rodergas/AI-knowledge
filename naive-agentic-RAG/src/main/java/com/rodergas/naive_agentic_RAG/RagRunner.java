package com.rodergas.naive_agentic_RAG;

import com.rodergas.naive_agentic_RAG.config.ProjectPaths;
import com.rodergas.naive_agentic_RAG.config.RagProperties;
import com.rodergas.naive_agentic_RAG.eval.EvalQuestion;
import com.rodergas.naive_agentic_RAG.eval.ReportWriter;
import com.rodergas.naive_agentic_RAG.rag.AgenticRag;
import com.rodergas.naive_agentic_RAG.rag.NaiveRag;
import com.rodergas.naive_agentic_RAG.rag.RagAnswer;
import com.rodergas.naive_agentic_RAG.search.InMemorySearch;
import com.rodergas.naive_agentic_RAG.trace.Trace;
import com.rodergas.naive_agentic_RAG.trace.TraceStore;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Runs every evaluation question through both systems {@code rag.runs} times, writes every trace to
 * traces.json and the aggregated table to results.md.
 */
@Component
@ConditionalOnProperty(name = "rag.runner-enabled", havingValue = "true", matchIfMissing = true)
public class RagRunner implements ApplicationRunner {

    private final InMemorySearch search;
    private final NaiveRag naive;
    private final AgenticRag agentic;
    private final TraceStore traces;
    private final RagProperties props;
    private final ProjectPaths paths;

    public RagRunner(InMemorySearch search, NaiveRag naive, AgenticRag agentic, TraceStore traces,
                     RagProperties props, ProjectPaths paths) {
        this.paths = paths;
        this.search = search;
        this.naive = naive;
        this.agentic = agentic;
        this.traces = traces;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<EvalQuestion> questions = EvalQuestion.DEFAULT;
        traces.clear();
        search.index(); // build or load index.json before timing anything

        List<Trace> all = new ArrayList<>();
        for (int run = 1; run <= props.runs(); run++) {
            for (EvalQuestion q : questions) {
                System.out.printf("%n=== run %d/%d · %s%n", run, props.runs(), q.question());
                all.add(print(q, naive.answerQuestion(search, q.question(), props.naiveK())));
                all.add(print(q, agentic.runAgent(search, q.question())));
            }
        }

        ReportWriter.write(paths.resolve(props.reportPath()), props.chatModel(), props.runs(), questions, all);
        System.out.printf("%nTraces written to %s, table written to %s%n", paths.resolve(props.tracesPath()), paths.resolve(props.reportPath()));
    }

    private static Trace print(EvalQuestion q, RagAnswer r) {
        Trace t = r.trace();
        System.out.printf("--- %s | %s | searches=%s | calls=%d | tokens in/out=%d/%d | %d ms%n%s%n",
                t.system(), q.isCorrect(r.answer()) ? "CORRECT" : "WRONG", t.searches(), t.modelCalls(),
                t.inputTokens(), t.outputTokens(), t.latencyMs(), r.answer());
        return t;
    }
}
