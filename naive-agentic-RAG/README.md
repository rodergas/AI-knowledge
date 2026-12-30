# Naive RAG vs Agentic RAG

A small Java / Spring Boot program that answers questions about an invented gym, **Forja Fitness**, in two ways and compares them:

- **Naive RAG**: one search (top 3 documents) and one model call with that context.
- **Agentic RAG**: the model gets a `search_documentation` tool and decides when to search, what to search for and when to stop, with a limit of 5 iterations.

Each question runs through both systems several times. The program records a trace of every run and builds a comparison table.

## What it is meant to demonstrate

The company is invented, so the model can't know anything about it. Any correct fact in an answer has to come from the corpus. The corpus (`src/main/resources/corpus/forja-fitness.json`, 10 short documents) was written to expose where naive retrieval breaks:

| Situation | Example question | Why naive RAG struggles |
|---|---|---|
| **3-document chain** | *How many people fit in the Tuesday evening spinning class?* → 18 | The answer needs `forja-001` (Tuesday spinning is taught by Lucía Berbegal), `forja-002` (she holds a FACI Level 2 certification) and `forja-003` (Level 2 sessions are capped at 18). `forja-003` never mentions "spinning" or "Forja", so one search on the question rarely retrieves it. The agent can follow the chain with several searches. |
| **Distractors** | same question | `forja-010` mentions 24 new bikes and `forja-009` says places are "limited". Both tempt a wrong answer. |
| **Formal vs colloquial vocabulary** | *Can I freeze my membership while I'm travelling?* | `forja-004` is written as "temporary suspension of membership" and never uses "freeze", "pause" or "travel". The agent is told to rephrase queries in formal terms. |
| **Simple lookup** | *How much is the Plus plan?* | One document is enough, so naive RAG should do just as well, at lower cost. |
| **Not in the corpus** | *Is there a swimming pool?* | Shows whether each system admits it doesn't know. |
| **Small talk** | *Hi! Thanks for your help yesterday.* | The agent shouldn't search at all. Naive RAG always does. |

The expected trade-off: the agent is more accurate on multi-hop and vocabulary-mismatch questions, but makes more model calls and uses more tokens and time. The comparison table puts numbers on that trade-off, so you can decide which questions to send to each system.

## How it works

```
src/main/java/com/rodergas/naive_agentic_RAG/
├── search/InMemorySearch.java   in-memory vector search, embeddings cached in index.json
├── rag/NaiveRag.java            answerQuestion(search, question, k)
├── rag/AgenticRag.java          runAgent(search, question) + search_documentation tool
├── trace/                       per-question trace (Trace, TraceBuilder, TraceStore → traces.json)
├── eval/EvalQuestion.java       evaluation questions + automatic correctness checks
├── eval/ReportWriter.java       aggregates traces into results.md
└── RagRunner.java               runs everything at startup
```

- **Search.** On first use, each document (title + text, one chunk per document) is embedded and the vectors are saved to `index.json`. Later runs reuse that file unless the embedding model or the corpus has changed. `search(query, k)` returns the `k` most similar chunks (cosine similarity, higher is better) with id, title, source, date and text. Embeddings are requested with `encoding_format: "float"`. The course's endpoint returns unusable vectors with the default format.
- **Naive RAG.** Searches once with `k = 3` and asks the model to answer only from that context, citing document ids.
- **Agentic RAG.** A system prompt explains when to search (any question about the gym, and again to follow a lead or rephrase) and when not to (greetings, off-topic questions). `search_documentation(query)` returns 2 chunks with their ids. A single model message can contain several tool calls: each one is executed and answered with its own `tool_call_id`. If the model still wants to search after 5 model calls, the agent returns a fixed warning instead of a made-up answer.
- **Traces.** Every run of either system adds one entry to `traces.json`: the question, the system (`naive` or `agentic`), each search with its query and the ids it returned, the number of model calls, input and output tokens summed over all calls, total latency, and the answer. Tokens count chat calls only, not the embedding calls.

## Requirements

- JDK 25 or newer
- An OpenAI-compatible endpoint with a chat model that supports tool calling, and an embedding model

Maven comes through the included wrapper (`mvnw`).

## Configuration

Credentials and models are read from environment variables:

| Variable | Meaning |
|---|---|
| `OPENAI_BASE_URL` | Base URL of the OpenAI-compatible API (optional; defaults to OpenAI) |
| `OPENAI_API_KEY` | API key |
| `MODEL` | Chat model |
| `EMBED_MODEL` | Embedding model |

Other settings are in `src/main/resources/application.yaml`:

| Property | Default | Meaning |
|---|---|---|
| `rag.corpus` | `classpath:corpus/forja-fitness.json` | Corpus file |
| `rag.output-dir` | *(empty)* | Folder that relative output paths are resolved against; empty means the project folder (the one with `pom.xml`) |
| `rag.index-path` | `index.json` | Embedding cache |
| `rag.traces-path` | `traces.json` | Trace output |
| `rag.report-path` | `results.md` | Comparison table output |
| `rag.runs` | `3` | Runs per question and system |
| `rag.naive-k` | `3` | Documents retrieved by naive RAG |
| `rag.agent-tool-k` | `2` | Documents returned by each `search_documentation` call |
| `rag.agent-max-iterations` | `5` | Maximum model calls for the agent |
| `rag.runner-enabled` | `true` | Run the evaluation at startup |

Any property can be overridden on the command line, for example `--rag.runs=1`.

## Running

PowerShell:

```powershell
$env:OPENAI_BASE_URL="https://..."; $env:OPENAI_API_KEY="..."; $env:MODEL="..."; $env:EMBED_MODEL="..."
./mvnw spring-boot:run
```

Bash:

```bash
export OPENAI_BASE_URL=https://... OPENAI_API_KEY=... MODEL=... EMBED_MODEL=...
./mvnw spring-boot:run
```

In IntelliJ, run `NaiveAgenticRagApplication` with those variables set in the run configuration.

To run a single pass instead of three: `./mvnw spring-boot:run -Dspring-boot.run.arguments=--rag.runs=1`

The program:

1. builds or loads `index.json`;
2. deletes the old `traces.json`;
3. runs every evaluation question through naive RAG and the agent, `rag.runs` times, and prints each answer with its searches, model calls, tokens, latency and an automatic CORRECT/WRONG verdict;
4. writes `traces.json` and `results.md`.

All output files are written to the `naive-agentic-RAG/` project folder, whatever the working directory is. (IntelliJ often starts the program from the repository root.) Set `rag.output-dir`, or give an absolute path, to write them somewhere else.

## Output

`results.md` has one row per question and system:

| Column | Meaning |
|---|---|
| Searches (min–max) | Fewest and most searches over the runs |
| Model calls (avg) | Chat calls per run |
| Total tokens (avg/run) | Input + output tokens per run |
| Latency (avg) | Wall-clock time per run, including searches |
| Correct | Runs whose answer passed the check, e.g. `2/3` |

The correctness checks are keyword heuristics (listed at the bottom of `results.md` and in `EvalQuestion.java`), for example "mentions 18 and does not give 24 as the capacity". They are a quick signal, not a verdict: read the answers in `traces.json` before drawing conclusions.

## Tests

```bash
./mvnw test
```

The tests don't need credentials. They check that the Spring context starts (with the runner disabled) and that the report aggregation and the correctness checks work, using fake traces.

## Adapting it

- **Different corpus.** Replace `forja-fitness.json` with an array of `{id, title, source, date, text}` objects. `index.json` rebuilds automatically.
- **Different questions.** Edit `EvalQuestion.DEFAULT`.
- **Agent behaviour.** Edit `SYSTEM_PROMPT` and the tool definition in `AgenticRag.java`.
