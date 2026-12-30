package com.rodergas.naive_agentic_RAG.config;

import org.springframework.stereotype.Component;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Resolves output files (index.json, traces.json, results.md) against the project directory,
 * so they land in naive-agentic-RAG/ whatever the working directory is (IntelliJ often uses the repo root).
 */
@Component
public class ProjectPaths {

    private final Path baseDir;

    public ProjectPaths(RagProperties props) {
        this.baseDir = props.outputDir() != null && !props.outputDir().isBlank()
                ? Path.of(props.outputDir()).toAbsolutePath()
                : detectProjectDir();
    }

    public Path resolve(String path) {
        Path p = Path.of(path);
        return p.isAbsolute() ? p : baseDir.resolve(p).normalize();
    }

    public Path baseDir() {
        return baseDir;
    }

    /**
     * Walks up from where the compiled classes live (target/classes or target/app.jar) to the
     * directory holding pom.xml. Falls back to the working directory.
     */
    private static Path detectProjectDir() {
        try {
            Path dir = Path.of(ProjectPaths.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            for (Path d = dir; d != null; d = d.getParent()) {
                if (Files.isRegularFile(d.resolve("pom.xml"))) return d;
            }
        } catch (URISyntaxException | SecurityException | NullPointerException | IllegalArgumentException ignored) {
            // fall through
        }
        return Path.of("").toAbsolutePath();
    }
}
