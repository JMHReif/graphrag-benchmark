# GraphRAG Benchmark Demo: Build Spec

Build a small GraphRAG app in Java (LangChain4j + Neo4j) over a made-up software-support knowledge graph, plus a benchmark that scores it with an LLM judge.

Use the names in this document exactly. Do not invent labels, relationship types or properties. If something you need is missing, say so instead of guessing.

## What to build

1. A **GraphRAG retriever**: find seed chunks by vector search, then follow graph connections from those seeds with Cypher to collect connected facts (bugs, releases, tickets, customers, policies) that text similarity alone cannot see.
2. A **vector-only retriever** as a baseline, using the same vector search and nothing else.
3. A **benchmark** that asks 12 questions through an assistant, grades each answer with an LLM judge, and prints scores per question and per category. The same run must work with either retriever.

## Stack

Java 17+, Maven, Neo4j 5.18+ (vector index required), LangChain4j with OpenAI (`langchain4j-open-ai`: `OpenAiChatModel` and `OpenAiEmbeddingModel`). An OpenAI API key is required.

Config comes from environment variables, or from a git-ignored `.env` file in the project root (one `KEY=value` per line): `OPENAI_API_KEY`, `CHAT_MODEL` (default `gpt-4o-mini`), `EMBEDDING_MODEL` (default `text-embedding-3-small`), `NEO4J_URI` (default `bolt://localhost:7687`), `NEO4J_USER` (`neo4j`), `NEO4J_PASSWORD` (`letmein123`).

- Chat model, used for both answering and judging: `gpt-4o-mini`, read from `CHAT_MODEL` so it can be swapped without code changes.
- Embedding model: `text-embedding-3-small` (1536 dimensions). It must be the same model `GraphSeeder` used to embed the chunks, and the vector index dimension must match. If you ever change embedding models, run `DROP INDEX chunkEmbeddings IF EXISTS` and re-seed.

Use LangChain4j core (`langchain4j`, `langchain4j-open-ai`) and the official Neo4j Java driver. Do not add the `langchain4j-community-neo4j*` modules: vector search is a plain Cypher call (`db.index.vector.queryNodes`) through the driver, so they are not needed.

Pin LangChain4j through its BOM, with a current Neo4j Java driver 5.x.

## Graph model

Made-up domain: two products (Aurora, Beacon) with releases, bugs, features, customers, support tickets, and two policy documents.

The graph is defined in `src/main/java/com/neo4j/webinar/ingest/GraphSeeder.java`. **Read it before writing any Cypher.** It is the source of truth for node labels and properties, relationship types and directions, the chunk nodes (text and embedding properties) and the vector index (name, dimension, similarity function). Do not guess any of these.

## Retrievers

Both implement LangChain4j's `ContentRetriever` so they can be swapped in `Main`.

**Vector-only:** embed the question, query the vector index for the top K chunks, return their text.

**GraphRAG:** do the same vector search for seeds, then, for each seed chunk, run one parameterized Cypher query that starts at the entities the chunk `MENTIONS` and expands up to two hops through the other relationships. Exclude `MENTIONS` (so the walk does not hop into other chunks) and do not walk through `Product` nodes, which connect to almost everything and flood the context. Two hops is required: `Bug <-[:REPORTS]- Ticket -[:FILED_BY]-> Customer` is two hops, and one hop never reaches the customer. Return the seed text plus the connected facts as short readable lines (for example `Bug X affects Release Y`).

Cypher rules: use only the schema defined in `GraphSeeder.java`, pass values as parameters, keep it to two hops with a `LIMIT`, and still return the chunk text if a seed has no connections.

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

`mvn compile exec:java -Dexec.args=<mode>`: `seed` loads the graph (safe to run twice), `context <question>` prints the retrieved context for one question, and no argument runs the full benchmark.

On the `main` branch the default run uses the vector-only baseline. The finished GraphRAG retriever is on the `solution-test` branch and in `src/main/resources/solution/`; there the default run uses GraphRAG and `vector` runs the baseline.

## Done when

The benchmark runs end to end with both retrievers, and the GraphRAG context for a multi-hop question contains connected facts that the vector-only context for the same question does not.