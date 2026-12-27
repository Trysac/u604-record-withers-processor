package io.github.trysac.record_withers_processor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.record_withers_processor.InMemoryCompiler.Result;
import java.util.Map;
import java.util.Set;
import javax.lang.model.SourceVersion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** End-to-end tests: sources are compiled in memory with the processor and then executed. */
class WithersProcessorTest {

  private static final String PROBE =
      """
      package demo;

      public final class Probe {
        public static final long[] ARR = {1L};

        public static Object run() throws Exception {
          %s
        }
      }
      """;

  private static final String USER =
      """
      package demo;

      import io.github.trysac.record_withers_processor.Withers;

      @Withers record User(String name, int age) implements UserWithers {}
      """;

  private static final String PERSON =
      """
      package demo;

      import io.github.trysac.record_withers_processor.Withers;

      @interface Nullable {}

      @Withers
      record Person(String name, @Nullable String nick, int age) implements PersonWithers {}
      """;

  private static final String CHECKED =
      """
      package demo;

      import io.github.trysac.record_withers_processor.Withers;

      @Withers
      record Checked(String name, int age) implements CheckedWithers {
        Checked {
          if (age < 0) {
            throw new IllegalArgumentException("age must be >= 0");
          }
        }
      }
      """;

  private static Map<String, String> sources(String records, String body) {
    return Map.of("demo.Records", records, "demo.Probe", PROBE.formatted(body));
  }

  private static Object run(String records, String body) throws Exception {
    Result result = InMemoryCompiler.compile(sources(records, body));
    assertTrue(result.success(), () -> String.join("; ", result.errorMessages()));
    return result.run();
  }

  private static void assertError(Result result, String text) {
    assertFalse(result.success());
    boolean found = result.errorMessages().stream().anyMatch(m -> m.contains(text));
    assertTrue(found, () -> String.join("; ", result.errorMessages()));
  }

  @Test
  void withAgeReturnsAnEqualRecord() throws Exception {
    String body =
        """
        return new User("Ana", 30).withAge(31).equals(new User("Ana", 31));
        """;
    assertEquals(true, run(USER, body));
  }

  @Test
  @DisplayName("the original record never changes")
  void theOriginalRecordNeverChanges() throws Exception {
    String body =
        """
        User original = new User("Ana", 30);
        User changed = original.withAge(31);
        return original.age() == 30 && changed.age() == 31 && original.withAge(30) == original;
        """;
    assertEquals(true, run(USER, body));
  }

  @Test
  @DisplayName("copy keeps the components that were not set")
  void copyKeepsTheComponentsThatWereNotSet() throws Exception {
    String body =
        """
        User user = new User("Ana", 30);
        User both = user.copy(b -> b.name("Eva").age(5));
        User kept = user.copy(b -> b.age(7));
        return both.equals(new User("Eva", 5)) && kept.equals(new User("Ana", 7));
        """;
    assertEquals(true, run(USER, body));
  }

  @Test
  void stagedBuilderBuildsTheRecord() throws Exception {
    String body =
        """
        return UserBuilder.builder().name("Ana").age(30).build().equals(new User("Ana", 30));
        """;
    assertEquals(true, run(USER, body));
  }

  @Test
  void skippingARequiredStageDoesNotCompile() {
    String skipName = "return UserBuilder.builder().age(30).build();";
    assertError(InMemoryCompiler.compile(sources(USER, skipName)), "cannot find symbol");
    String skipAge = "return UserBuilder.builder().name(\"Ana\").build();";
    assertError(InMemoryCompiler.compile(sources(USER, skipAge)), "cannot find symbol");
  }

  @Test
  void nullableComponentsAreOptionalInTheFinalStage() throws Exception {
    String body =
        """
        Person p = PersonBuilder.builder().name("Ana").age(3).build();
        Person q = PersonBuilder.builder().name("Ana").age(3).nick("x").build();
        return p.nick() == null && "x".equals(q.nick()) && q.withNick(null).nick() == null;
        """;
    assertEquals(true, run(PERSON, body));
    String missing = "return PersonBuilder.builder().name(\"Ana\").build();";
    assertError(InMemoryCompiler.compile(sources(PERSON, missing)), "cannot find symbol");
  }

  @Test
  void genericRecordsCompile() throws Exception {
    String records =
        """
        package demo;

        import io.github.trysac.record_withers_processor.Withers;

        @Withers
        record Pair<A, B>(A first, B second) implements PairWithers<A, B> {}

        @Withers
        record Box<T extends Comparable<T>>(T value, int count) implements BoxWithers<T> {}
        """;
    String body =
        """
        Pair<String, Integer> p = new Pair<>("a", 1);
        Pair<String, Integer> q = p.withSecond(2);
        Pair<String, Integer> r = PairBuilder.<String, Integer>builder().first("x").second(3).build();
        Pair<String, Integer> s = p.copy(b -> b.second(9));
        Box<String> box = new Box<>("a", 1);
        Box<String> built = BoxBuilder.<String>builder().value("z").count(3).build();
        return q.equals(new Pair<>("a", 2)) && p.second() == 1 && r.first().equals("x")
            && s.equals(new Pair<>("a", 9)) && box.withCount(2).count() == 2
            && built.value().equals("z");
        """;
    assertEquals(true, run(records, body));
  }

  @Test
  void arrayComponentsCompile() throws Exception {
    String records =
        """
        package demo;

        import io.github.trysac.record_withers_processor.Withers;

        @Withers
        record Data(int[] values, String[] names) implements DataWithers {}
        """;
    String body =
        """
        int[] v = {1, 2};
        Data d = new Data(v, new String[] {"a"});
        Data e = d.withValues(new int[] {3});
        return d.withValues(v) == d && e.values()[0] == 3 && d.values()[0] == 1
            && d.withNames(d.names()) == d && DataBuilder.builder().values(v).names(d.names()).build().equals(d);
        """;
    assertEquals(true, run(records, body));
  }

  @Test
  void primitiveComponentsKeepTheSameInstanceWhenUnchanged() throws Exception {
    String records =
        """
        package demo;

        import io.github.trysac.record_withers_processor.Withers;

        @Withers
        record Prims(boolean flag, byte b, short s, char c, int i, long l, float f, double d)
            implements PrimsWithers {}
        """;
    String body =
        """
        Prims p = new Prims(true, (byte) 1, (short) 2, 'c', 3, 4L, Float.NaN, Double.NaN);
        return p.withFlag(true) == p && p.withB((byte) 1) == p && p.withS((short) 2) == p
            && p.withC('c') == p && p.withI(3) == p && p.withL(4L) == p
            && p.withF(Float.NaN) == p && p.withD(Double.NaN) == p
            && p.withI(4).i() == 4 && p.withF(1f).f() == 1f && p.withD(1.0).d() == 1.0
            && p.withFlag(false) != p && p.withL(5L).l() == 5L;
        """;
    assertEquals(true, run(records, body));
  }

  @Test
  void theCompactConstructorAlwaysRuns() throws Exception {
    String body =
        """
        try {
          new Checked("Ana", 1).withAge(-1);
          return "no exception";
        } catch (IllegalArgumentException e) {
          return e.getMessage();
        }
        """;
    assertEquals("age must be >= 0", run(CHECKED, body));
  }

  @Test
  void nestedAndEmptyRecordsCompile() throws Exception {
    String records =
        """
        package demo;

        import io.github.trysac.record_withers_processor.Withers;

        class Outer {
          @Withers
          record Inner(int a) implements OuterInnerWithers {}
        }

        @Withers
        record Empty() implements EmptyWithers {}
        """;
    String body =
        """
        Outer.Inner i = new Outer.Inner(1);
        Empty e = new Empty();
        return i.withA(2).a() == 2 && OuterInnerBuilder.builder().a(5).build().a() == 5
            && e.copy(b -> {}).equals(e) && EmptyBuilder.builder().build().equals(e);
        """;
    assertEquals(true, run(records, body));
  }

  @Test
  void publicRecordsGetPublicGeneratedTypes() throws Exception {
    String record =
        """
        package demo;

        import io.github.trysac.record_withers_processor.Withers;

        @Withers
        public record User(String name, int age) implements UserWithers {}
        """;
    String body = "return new User(\"Ana\", 30).withAge(31).age();";
    Result result =
        InMemoryCompiler.compile(Map.of("demo.User", record, "demo.Probe", PROBE.formatted(body)));
    assertTrue(result.success(), () -> String.join("; ", result.errorMessages()));
    assertEquals(31, result.run());
    assertTrue(result.generatedSources().get("demo.UserWithers").contains("public interface"));
    assertTrue(result.generatedSources().get("demo.UserBuilder").contains("public final class"));
  }

  @Test
  void generatedSourceIsIdenticalAcrossCompilations() {
    Result first = InMemoryCompiler.compile(sources(USER, "return 1;"));
    Result second = InMemoryCompiler.compile(sources(USER, "return 1;"));
    assertTrue(first.success(), () -> String.join("; ", first.errorMessages()));
    assertEquals(Set.of("demo.UserWithers", "demo.UserBuilder"), first.generatedSources().keySet());
    assertEquals(first.generatedSources(), second.generatedSources());
    String withers = first.generatedSources().get("demo.UserWithers");
    assertTrue(withers.contains("default demo.User withAge(int age) {"));
    assertFalse(withers.contains("public interface"));
  }

  @Test
  @DisplayName("compiles with -Xlint:all -Werror")
  void compilesWithXlintAllWerror() {
    // InMemoryCompiler passes "-Xlint:all -Werror" as separate options.
    Result result = InMemoryCompiler.compile(sources(USER, "return 1;"));
    assertTrue(result.success(), () -> String.join("; ", result.errorMessages()));
  }

  @Test
  void rejectsClassesAndInterfaces() {
    String records =
        """
        package demo;

        import io.github.trysac.record_withers_processor.Withers;

        @Withers class Plain {}
        """;
    Result result = InMemoryCompiler.compile(sources(records, "return 1;"));
    assertError(result, "@Withers can only be applied to records");
  }

  @Test
  void rejectsPrivateNestedRecords() {
    String records =
        """
        package demo;

        import io.github.trysac.record_withers_processor.Withers;

        class Outer {
          @Withers private record Inner(int a) {}
        }
        """;
    Result result = InMemoryCompiler.compile(sources(records, "return 1;"));
    assertError(result, "@Withers needs a record that is not private");
  }

  @Test
  void reportsGeneratedNameClashes() {
    String records =
        """
        package demo;

        import io.github.trysac.record_withers_processor.Withers;

        @Withers
        record OuterInner(int a) implements OuterInnerWithers {}

        class Outer {
          @Withers
          record Inner(int a) implements OuterInnerWithers {}
        }
        """;
    Result result = InMemoryCompiler.compile(sources(records, "return 1;"));
    assertError(result, "could not generate");
  }

  @Test
  void declaresItsAnnotationAndSourceVersion() {
    WithersProcessor processor = new WithersProcessor();
    Set<String> expected = Set.of("io.github.trysac.record_withers_processor.Withers");
    assertEquals(expected, processor.getSupportedAnnotationTypes());
    assertEquals(SourceVersion.latestSupported(), processor.getSupportedSourceVersion());
  }
}
