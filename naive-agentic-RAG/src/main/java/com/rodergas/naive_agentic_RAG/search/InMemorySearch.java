package com.rodergas.naive_agentic_RAG.search;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.openai.client.OpenAIClient;
import com.openai.models.embeddings.CreateEmbeddingResponse;
import com.openai.models.embeddings.Embedding;
import com.openai.models.embeddings.EmbeddingCreateParams;
import com.rodergas.naive_agentic_RAG.config.ProjectPaths;
import com.rodergas.naive_agentic_RAG.config.RagProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * In-memory vector search. Embeddings of the corpus are computed once and cached in index.json;
 * the cache is reused as long as the embedding model and the corpus have not changed.
 */
@Component
public class InMemorySearch implements Searcher {

    private static final Logger log = LoggerFactory.getLogger(InMemorySearch.class);

    /** On-disk format of index.json. */
    public record IndexedChunk(Chunk chunk, float[] embedding) {}
    public record IndexFile(String embeddingModel, List<IndexedChunk> chunks) {}

    private final ObjectProvider<OpenAIClient> client;
    private final RagProperties props;
    private final ObjectMapper mapper;
    private final Path indexPath;
    private volatile List<IndexedChunk> index;

    public InMemorySearch(ObjectProvider<OpenAIClient> client, RagProperties props, ObjectMapper mapper,
                          ProjectPaths paths) {
        this.indexPath = paths.resolve(props.indexPath());
        this.client = client;
        this.props = props;
        this.mapper = mapper;
    }

    @Override
    public List<SearchResult> search(String query, int k) {
        float[] q = embed(List.of(query)).getFirst();
        return index().stream()
                .map(ic -> SearchResult.of(ic.chunk(), cosine(q, ic.embedding())))
                .sorted(Comparator.comparingDouble(SearchResult::similarity).reversed())
                .limit(k)
                .toList();
    }

    /** Loads index.json if it is still valid, otherwise embeds the corpus and writes it. */
    public synchronized List<IndexedChunk> index() {
        if (index != null) return index;
        List<Chunk> corpus = loadCorpus();
        Path path = indexPath;
        try {
            if (Files.exists(path)) {
                IndexFile file = mapper.readValue(path.toFile(), IndexFile.class);
                List<Chunk> cached = file.chunks().stream().map(IndexedChunk::chunk).toList();
                if (props.embeddingModel().equals(file.embeddingModel()) && cached.equals(corpus)) {
                    log.info("Loaded {} embeddings from {}", cached.size(), path.toAbsolutePath());
                    return index = file.chunks();
                }
                log.info("{} is stale (model or corpus changed), rebuilding", path);
            }
            List<float[]> vectors = embed(corpus.stream().map(Chunk::embeddingInput).toList());
            List<IndexedChunk> built = IntStream.range(0, corpus.size())
                    .mapToObj(i -> new IndexedChunk(corpus.get(i), vectors.get(i)))
                    .toList();
            mapper.writeValue(path.toFile(), new IndexFile(props.embeddingModel(), built));
            log.info("Embedded {} chunks and saved them to {}", built.size(), path.toAbsolutePath());
            return index = built;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private List<Chunk> loadCorpus() {
        try (InputStream in = props.corpus().getInputStream()) {
            return mapper.readValue(in, new TypeReference<List<Chunk>>() {});
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read corpus " + props.corpus(), e);
        }
    }

    private List<float[]> embed(List<String> inputs) {
        EmbeddingCreateParams params = EmbeddingCreateParams.builder()
                .model(props.embeddingModel())
                .inputOfArrayOfStrings(inputs)
                // The course service returns unusable vectors with the default (base64) format.
                .encodingFormat(EmbeddingCreateParams.EncodingFormat.FLOAT)
                .build();
        CreateEmbeddingResponse response = client.getObject().embeddings().create(params);
        return response.dataOrThrow().stream()
                .sorted(Comparator.comparingLong(Embedding::indexOrThrow))
                .map(e -> toArray(e.embeddingValue().asFloats()))
                .toList();
    }

    private static float[] toArray(List<Float> values) {
        float[] out = new float[values.size()];
        for (int i = 0; i < out.length; i++) out[i] = values.get(i);
        return out;
    }

    static double cosine(float[] a, float[] b) {
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        return (na == 0 || nb == 0) ? 0 : dot / (Math.sqrt(na) * Math.sqrt(nb));
    }
}
