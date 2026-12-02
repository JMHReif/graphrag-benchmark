# GraphRAG Benchmark Demo: Build Spec

Build a small GraphRAG app in Java (LangChain4j + Neo4j) over a made-up software-support knowledge graph, plus a benchmark that scores it with an LLM judge.

Use the names in this document exactly. Do not invent labels, relationship types or properties. If something you need is missing, say so instead of guessing.

## What to build

1. A **GraphRAG retriever**: find seed chunks by vector search, then follow graph connections from those seeds with Cypher to collect connected facts (bugs, releases, tickets, customers, policies) that text similarity alone cannot see.
2. A **vector-only retriever** as a baseline, using the same vector search and nothing else.
3. A **benchmark** that asks 12 questions through an assistant, grades each answer with an LLM judge, and prints scores per question and per category. The same run must work with either retriever.

## Stack

Java 17+, Maven, Neo4j 5.18+ (vector index required), LangChain4j with Ollama (`langchain4j-ollama`: `OllamaChatModel`, and `OllamaEmbeddingModel` if embeddings also run on Ollama). No API key is needed.

Config comes from env vars: `OLLAMA_BASE_URL` (default `http://localhost:11434`), `OLLAMA_CHAT_MODEL`, `NEO4J_URI` (default `bolt://localhost:7687`), `NEO4J_USER` (`neo4j`), `NEO4J_PASSWORD` (`letmein123`).

Models run locally on a MacBook Pro (Apple M3 Max), so they must be small and fast enough for a live demo:

- Chat model, used for both answering and judging: `granite4.2:8b`, read from `OLLAMA_CHAT_MODEL` so it can be swapped without code changes.
- Embedding model: `mxbai-embed-large` (1024 dimensions). It must be the same model `GraphSeeder` used to embed the chunks, and the vector index dimension must match.

Ollama's default context window is 4096 tokens, which silently truncates retrieved context. Set the chat model's context window (`numCtx`) to at least 8192.

Use LangChain4j core (`langchain4j`, `langchain4j-ollama`) and the official Neo4j Java driver. Do not add the `langchain4j-community-neo4j*` modules: vector search is a plain Cypher call (`db.index.vector.queryNodes`) through the driver, so they are not needed.

Pin LangChain4j through its BOM, with a current Neo4j Java driver 5.x.

## Graph model

Made-up domain: two products (Aurora, Beacon) with releases, bugs, features, customers, support tickets, and two policy documents.

The graph is defined in `src/main/java/com/neo4j/webinar/ingest/GraphSeeder.java`. **Read it before writing any Cypher.** It is the source of truth for node labels and properties, relationship types and directions, the chunk nodes (text and embedding properties) and the vector index (name, dimension, similarity function). Do not guess any of these.

## Retrievers

Both implement LangChain4j's `ContentRetriever` so they can be swapped in `Main`.

**Vector-only:** embed the question, query the vector index for the top K chunks, return their text.

**GraphRAG:** do the same vector search for seeds, then run one parameterized Cypher query that expands one hop from the seeds through the relationships above. Return the seed text plus the connected facts as short readable lines (for example `Bug X affects Release Y`).

Cypher rules: use only the schema defined in `GraphSeeder.java`, pass values as parameters, keep it to one hop with a `LIMIT`, and still return the chunk text if a seed has no connections.

## Assistant

A LangChain4j `AiServices` interface with one method: question in, answer out. Tell the model to answer only from the retrieved context and to say so when the context lacks the answer.

## Benchmark

- 12 questions in `src/main/resources/benchmark_questions.json`, a JSON array of objects in this format:

  ```
  {
    "id": "Q1",
    "category": "simple_factual",
    "question": "Which release fixed the SAML SSO login timeout bug?",
    "goldAnswer": "Aurora 3.2 fixed BUG-101, the SAML SSO login timeout bug.",
    "unanswerable": false
  }
  ```

  `id` is stable and never renumbered. `category` is one of `simple_factual`, `multi_hop`, `comparison_aggregation`, `temporal`, `unanswerable`. `unanswerable` is true when the data contains no answer.
- The judge compares the assistant's answer with `goldAnswer` and returns three values plus a short rationale. Use temperature 0.

  ```
  correctness:         0 = wrong or missing the key facts,
                       1 = partially correct,
                       2 = fully correct and consistent with the gold reference
  faithfulness:        0 = states facts not supported by any real context,
                       1 = mostly grounded, minor unsupported additions,
                       2 = fully grounded
  appropriate_refusal: for unanswerable questions, true only if the system plainly
                       declined instead of guessing; false if it fabricated an answer.
                       For answerable questions, always true (not applicable).
  ```

  Flag **HALLUCINATION RISK** on any answer with faithfulness 0 or appropriate_refusal false.
- The runner prints per-question and per-category results and writes a CSV to `results/` that names the retriever used.

## Run modes

`mvn compile exec:java -Dexec.args=<mode>`: `seed` loads the graph (safe to run twice), no argument runs the benchmark with GraphRAG, `vector` runs it with the baseline.

## Done when

The benchmark runs end to end with both retrievers, and the GraphRAG context for a multi-hop question contains connected facts that the vector-only context for the same question does not.