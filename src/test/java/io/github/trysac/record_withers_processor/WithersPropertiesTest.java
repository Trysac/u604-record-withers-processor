package io.github.trysac.record_withers_processor;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.record_withers_processor.InMemoryCompiler.Result;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

/** Property: for any mix of component types the generated API behaves like the plain record. */
class WithersPropertiesTest {

  private static final List<String> TYPES =
      List.of(
          "int",
          "String",
          "long[]",
          "double",
          "java.util.List<String>",
          "boolean",
          "String",
          "long[]",
          "java.util.List<String>");

  private static final List<String> VALUES =
      List.of(
          "1",
          "\"s\"",
          "Probe.ARR",
          "2.5",
          "java.util.List.of(\"a\")",
          "true",
          "\"s\"",
          "Probe.ARR",
          "java.util.List.of(\"a\")");

  private static final String RECORD =
      """
      package demo;

      import io.github.trysac.record_withers_processor.Withers;

      @interface Nullable {}

      @Withers
      record R(%s) implements RWithers {}
      """;

  private static final String PROBE =
      """
      package demo;

      public final class Probe {
        public static final long[] ARR = {1L};

        public static Object run() {
          R r = new R(%s);
          R built = RBuilder.builder()%s.build();
          R expected = new R(%s);
          return r.copy(b -> {}).equals(r) && built.equals(expected)%s;
        }
      }
      """;

  @Provide
  Arbitrary<List<Integer>> specs() {
    return Arbitraries.integers().between(0, 8).list().ofMaxSize(5);
  }

  @Property(tries = 10)
  boolean generatedApiRoundTrips(@ForAll("specs") List<Integer> kinds) throws Exception {
    List<String> params = new ArrayList<>();
    List<String> values = new ArrayList<>();
    List<String> expected = new ArrayList<>();
    List<String> checks = new ArrayList<>();
    StringBuilder chain = new StringBuilder();
    for (int i = 0; i < kinds.size(); i++) {
      int kind = kinds.get(i);
      String annotation = kind >= 6 ? "@Nullable " : "";
      params.add(annotation + TYPES.get(kind) + " c" + i);
      values.add(VALUES.get(kind));
      checks.add(" && r.withC" + i + "(r.c" + i + "()) == r");
      if (kind < 6) {
        chain.append(".c").append(i).append('(').append(VALUES.get(kind)).append(')');
        expected.add(VALUES.get(kind));
      } else {
        expected.add("null");
      }
    }
    String record = RECORD.formatted(String.join(", ", params));
    String all = String.join(", ", values);
    String wanted = String.join(", ", expected);
    String probe = PROBE.formatted(all, chain, wanted, String.join("", checks));
    Result result = InMemoryCompiler.compile(Map.of("demo.Records", record, "demo.Probe", probe));
    assertTrue(result.success(), () -> String.join("; ", result.errorMessages()));
    return Boolean.TRUE.equals(result.run());
  }
}
