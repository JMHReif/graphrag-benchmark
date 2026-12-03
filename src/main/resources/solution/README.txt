SOLUTION FILES (not compiled -- they live under resources/)

If live coding goes sideways, restore the working version from the project root:

  cp src/main/resources/solution/GraphRagContentRetriever.java src/main/java/com/neo4j/webinar/retrieval/
  cp src/main/resources/solution/Main.java                     src/main/java/com/neo4j/webinar/Main.java

Then run:  mvn compile exec:java                       (GraphRAG)
           mvn compile exec:java -Dexec.args=vector    (vector-only baseline)

To see what the model is given for one question (GraphRAG, or context-vector for the baseline):
           mvn -q compile exec:java -Dexec.args="context Which open bugs affect customers on the Enterprise tier?"

The same finished code is on the solution-test branch.
