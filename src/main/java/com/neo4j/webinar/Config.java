package com.neo4j.webinar;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Tiny config helper so the demo runs with zero setup beyond a local Neo4j
 * and an OpenAI API key. Everything is overridable via environment
 * variables so you're not editing Java on stage.
 *
 * Lookup order: real environment variable, then an optional git-ignored
 * {@code .env} file in the working directory (KEY=value per line), then the default.
 */
public final class Config {

    // Must be declared before the constants below: static initializers run in order.
    private static final Map<String, String> DOT_ENV = loadDotEnv();

    public static final String NEO4J_URI = env("NEO4J_URI", "bolt://localhost:7687");
    public static final String NEO4J_USER = env("NEO4J_USER", "neo4j");
    public static final String NEO4J_PASSWORD = env("NEO4J_PASSWORD", "letmein123");

    public static final String OPENAI_API_KEY = env("OPENAI_API_KEY", "");
    // One chat model both answers the questions and judges them.
    public static final String CHAT_MODEL = env("CHAT_MODEL", "gpt-4o-mini");
    // Must match the model that embedded the chunks (and the vector index dimension).
    public static final String EMBEDDING_MODEL = env("EMBEDDING_MODEL", "text-embedding-3-small");

    private Config() {
    }

    public static void requireOpenAiKey() {
        if (OPENAI_API_KEY.isBlank()) {
            throw new IllegalStateException(
                    "Set OPENAI_API_KEY (environment variable or a line in .env), e.g.:\n" +
                    "  OPENAI_API_KEY=sk-...\n");
        }
    }

    private static String env(String key, String fallback) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            value = DOT_ENV.get(key);
        }
        return (value == null || value.isBlank()) ? fallback : value;
    }

    /** Reads simple KEY=value lines (an optional "export " prefix and quotes are tolerated). */
    private static Map<String, String> loadDotEnv() {
        Path file = Path.of(".env");
        if (!Files.isRegularFile(file)) {
            return Map.of();
        }
        Map<String, String> values = new HashMap<>();
        try {
            for (String raw : Files.readAllLines(file)) {
                String line = raw.strip();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                if (line.startsWith("export ")) {
                    line = line.substring("export ".length()).strip();
                }
                int eq = line.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String value = line.substring(eq + 1).strip();
                if (value.length() >= 2
                        && ((value.startsWith("\"") && value.endsWith("\""))
                        || (value.startsWith("'") && value.endsWith("'")))) {
                    value = value.substring(1, value.length() - 1);
                }
                values.put(line.substring(0, eq).strip(), value);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read .env", e);
        }
        return values;
    }
}
