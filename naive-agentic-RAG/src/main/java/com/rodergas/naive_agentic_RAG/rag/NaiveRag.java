package com.rodergas.naive_agentic_RAG.rag;

import com.openai.client.OpenAIClient;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.rodergas.naive_agentic_RAG.config.RagProperties;
import com.rodergas.naive_agentic_RAG.search.SearchResult;
import com.rodergas.naive_agentic_RAG.search.Searcher;
import com.rodergas.naive_agentic_RAG.trace.Trace;
import com.rodergas.naive_agentic_RAG.trace.TraceBuilder;
import com.rodergas.naive_agentic_RAG.trace.TraceStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.List;

/** Reference RAG: one search, then one model call with that context. */
@Service
public class NaiveRag {

    private static final String SYSTEM_PROMPT = """
            You are the assistant of Forja Fitness, a gym in Zaragoza.
            Answer the user's question using ONLY the documents in the context.
            If the context does not contain the answer, say you don't have that information.
            Cite the ids of the documents you used, e.g. [forja-001].
            """;

    private final ObjectProvider<OpenAIClient> client;
    private final RagProperties props;
    private final TraceStore traces;

    public NaiveRag(ObjectProvider<OpenAIClient> client, RagProperties props, TraceStore traces) {
        this.client = client;
        this.props = props;
        this.traces = traces;
    }

    public RagAnswer answerQuestion(Searcher search, String question, int k) {
        TraceBuilder trace = new TraceBuilder(question, "naive");

        List<SearchResult> results = search.search(question, k);
        trace.search(question, results);

        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(props.chatModel())
                .addSystemMessage(SYSTEM_PROMPT)
                .addUserMessage("Context:\n" + ContextFormatter.format(results) + "\n\nQuestion: " + question)
                .build();
        ChatCompletion completion = client.getObject().chat().completions().create(params);
        trace.modelCall(completion);

        String answer = completion.choicesOrThrow().getFirst().messageOrThrow().content().orElse("");
        Trace t = trace.finish(answer);
        traces.save(t);
        return new RagAnswer(answer, t);
    }
}
