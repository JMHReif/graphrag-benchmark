SOLUTION FILES (not compiled -- they live under resources/)

If live coding goes sideways, restore the working version from the project root:

  cp src/main/resources/solution/GraphRagContentRetriever.java src/main/java/com/neo4j/webinar/retrieval/
  cp src/main/resources/solution/Main.java                     src/main/java/com/neo4j/webinar/Main.java

Then run:  mvn compile exec:java                       (GraphRAG)
           mvn compile exec:java -Dexec.args=vector    (vector-only baseline)
