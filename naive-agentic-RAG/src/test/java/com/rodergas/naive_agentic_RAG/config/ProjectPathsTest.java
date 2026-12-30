package com.rodergas.naive_agentic_RAG.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectPathsTest {

    private static RagProperties props(String outputDir) {
        return new RagProperties(null, null, null, null, null, outputDir,
                "index.json", "traces.json", "results.md", 3, 3, 2, 5, false);
    }

    @Test
    void defaultsToTheFolderWithPomXml() {
        ProjectPaths paths = new ProjectPaths(props(""));
        assertTrue(Files.isRegularFile(paths.baseDir().resolve("pom.xml")));
        assertEquals(paths.baseDir().resolve("index.json"), paths.resolve("index.json"));
    }

    @Test
    void honoursExplicitOutputDirAndAbsolutePaths() {
        Path out = Path.of("some", "dir").toAbsolutePath();
        ProjectPaths paths = new ProjectPaths(props(out.toString()));
        assertEquals(out.resolve("results.md"), paths.resolve("results.md"));

        Path absolute = Path.of("x.json").toAbsolutePath();
        assertEquals(absolute, paths.resolve(absolute.toString()));
    }
}
