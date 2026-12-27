# Stack

## Used

| Tool | Why |
|---|---|
| Java 21 | Target runtime and compiler level; the code uses records, pattern matching for `instanceof`, switch expressions and text blocks. |
| `javax.annotation.processing` (JDK) | The annotation processing API; the only runtime dependency, provided by the JDK. |
| Maven | Build and test runner, declared in `pom.xml`. |
| JUnit 5 | Example-based tests. |
| jqwik | Property-based test in `WithersPropertiesTest`. |

## Discarded

| Tool | Why not |
|---|---|
| Runtime libraries | Not used: the generated code depends only on the JDK, and the specification allows no dependencies. |
