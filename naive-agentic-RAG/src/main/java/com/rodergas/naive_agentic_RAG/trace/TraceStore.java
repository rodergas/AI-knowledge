package com.rodergas.naive_agentic_RAG.trace;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rodergas.naive_agentic_RAG.config.ProjectPaths;
import com.rodergas.naive_agentic_RAG.config.RagProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Appends traces to traces.json (a JSON array). */
@Component
public class TraceStore {

    private final Path path;
    private final ObjectMapper mapper;

    public TraceStore(RagProperties props, ObjectMapper mapper, ProjectPaths paths) {
        this.path = paths.resolve(props.tracesPath());
        this.mapper = mapper;
    }

    public synchronized void save(Trace trace) {
        try {
            List<Trace> traces = new ArrayList<>(Files.exists(path)
                    ? mapper.readValue(path.toFile(), new TypeReference<List<Trace>>() {})
                    : List.of());
            traces.add(trace);
            mapper.writeValue(path.toFile(), traces);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public synchronized void clear() {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
