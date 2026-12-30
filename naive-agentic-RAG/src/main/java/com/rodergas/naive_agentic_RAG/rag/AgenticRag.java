package com.rodergas.naive_agentic_RAG.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.openai.client.OpenAIClient;
import com.openai.core.JsonValue;
import com.openai.models.FunctionDefinition;
import com.openai.models.FunctionParameters;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.openai.models.chat.completions.ChatCompletionMessage;
import com.openai.models.chat.completions.ChatCompletionMessageFunctionToolCall;
import com.openai.models.chat.completions.ChatCompletionMessageToolCall;
import com.openai.models.chat.completions.ChatCompletionToolMessageParam;
import com.rodergas.naive_agentic_RAG.config.RagProperties;
import com.rodergas.naive_agentic_RAG.search.SearchResult;
import com.rodergas.naive_agentic_RAG.search.Searcher;
import com.rodergas.naive_agentic_RAG.trace.Trace;
import com.rodergas.naive_agentic_RAG.trace.TraceBuilder;
import com.rodergas.naive_agentic_RAG.trace.TraceStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/** Agentic RAG: the model decides when and what to search, up to a fixed number of iterations. */
@Service
public class AgenticRag {

    static final String TOOL_NAME = "search_documentation";

    static final String ITERATION_LIMIT_WARNING =
            "I couldn't find a reliable answer within the allowed number of steps. "
                    + "Please rephrase the question or contact Forja Fitness reception directly.";

    private static final String SYSTEM_PROMPT = """
            You are the assistant of Forja Fitness, a gym in Zaragoza. You know NOTHING about Forja Fitness
            except what the tool `search_documentation` returns: it searches the gym's internal documentation
            and returns the 2 most relevant documents, each with its id.

            When to search:
            - Any question about Forja Fitness (classes, coaches, prices, policies, opening hours, facilities...).
              Never answer these from memory: always search first.
            - When a document you found mentions something you need to finish the answer (a coach, a
              certification, a federation, a policy...), search again for that specific thing. Some answers
              need several linked documents.
            - If a search returns nothing useful, try again with different words. Official documents use formal
              vocabulary, so rephrase colloquial questions (e.g. "freeze my membership" -> "temporary suspension
              of membership", "get my money back" -> "refund").
            - You may request several searches at once if they are independent.

            When NOT to search:
            - Greetings, thanks or small talk: reply briefly without searching.
            - Questions unrelated to Forja Fitness: say you can only help with questions about the gym.

            Answering:
            - Use only facts from the documents you retrieved, and cite their ids, e.g. [forja-001].
            - If after searching the documentation does not contain the answer, say so. Never make things up.
            - Answer concisely, in the same language as the user.
            """;

    private static final FunctionDefinition TOOL = FunctionDefinition.builder()
            .name(TOOL_NAME)
            .description("Searches Forja Fitness' internal documentation and returns the 2 most relevant "
                    + "documents with their id, title, source, date and text.")
            .parameters(FunctionParameters.builder()
                    .putAdditionalProperty("type", JsonValue.from("object"))
                    .putAdditionalProperty("properties", JsonValue.from(Map.of(
                            "query", Map.of(
                                    "type", "string",
                                    "description", "Search query, in English, phrased like the "
                                            + "documentation would phrase it."))))
                    .putAdditionalProperty("required", JsonValue.from(List.of("query")))
                    .putAdditionalProperty("additionalProperties", JsonValue.from(false))
                    .build())
            .build();

    private final ObjectProvider<OpenAIClient> client;
    private final RagProperties props;
    private final TraceStore traces;
    private final ObjectMapper mapper;

    public AgenticRag(ObjectProvider<OpenAIClient> client, RagProperties props, TraceStore traces,
                      ObjectMapper mapper) {
        this.client = client;
        this.props = props;
        this.traces = traces;
        this.mapper = mapper;
    }

    public RagAnswer runAgent(Searcher search, String question) {
        TraceBuilder trace = new TraceBuilder(question, "agentic");

        ChatCompletionCreateParams.Builder conversation = ChatCompletionCreateParams.builder()
                .model(props.chatModel())
                .addFunctionTool(TOOL)
                .addSystemMessage(SYSTEM_PROMPT)
                .addUserMessage(question);

        String answer = ITERATION_LIMIT_WARNING;
        for (int iteration = 1; iteration <= props.agentMaxIterations(); iteration++) {
            ChatCompletion completion = client.getObject().chat().completions().create(conversation.build());
            trace.modelCall(completion);

            ChatCompletionMessage message = completion.choicesOrThrow().getFirst().messageOrThrow();
            List<ChatCompletionMessageToolCall> toolCalls = message.toolCalls().orElse(List.of());
            if (toolCalls.isEmpty()) {
                answer = message.content().orElse("");
                break;
            }

            // The assistant turn must be echoed back, followed by one tool message per tool_call_id.
            conversation.addMessage(message);
            for (ChatCompletionMessageToolCall call : toolCalls) {
                conversation.addMessage(ChatCompletionToolMessageParam.builder()
                        .toolCallId(toolCallId(call))
                        .content(executeTool(call, search, trace))
                        .build());
            }
        }

        Trace t = trace.finish(answer);
        traces.save(t);
        return new RagAnswer(answer, t);
    }

    private static String toolCallId(ChatCompletionMessageToolCall call) {
        return call.isFunction()
                ? call.asFunction().id().orElseThrow()
                : call.asCustom().id().orElseThrow();
    }

    private String executeTool(ChatCompletionMessageToolCall call, Searcher search, TraceBuilder trace) {
        if (!call.isFunction()) return "Error: unknown tool.";
        ChatCompletionMessageFunctionToolCall.Function fn = call.asFunction().function().orElseThrow();
        if (!TOOL_NAME.equals(fn.name().orElse(""))) return "Error: unknown tool " + fn.name().orElse("") + ".";

        String query;
        try {
            JsonNode args = mapper.readTree(fn.arguments().orElse("{}"));
            query = args.path("query").asText("").trim();
        } catch (Exception e) {
            return "Error: arguments must be JSON like {\"query\": \"...\"}.";
        }
        if (query.isEmpty()) return "Error: the 'query' argument is required.";

        List<SearchResult> results = search.search(query, props.agentToolK());
        trace.search(query, results);
        return ContextFormatter.format(results);
    }
}
