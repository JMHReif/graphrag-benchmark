package com.neo4j.webinar.bench;

/**
 * Grades one answer against its gold reference. Implemented by
 * {@link LlmJudgeScorer} (prompt-and-parse-JSON judge), so {@link BenchmarkRunner}
 * doesn't care which judge is in use.
 */
public interface Scorer {
    ScoredAnswer score(BenchmarkQuestion question, String actualAnswer);
}
