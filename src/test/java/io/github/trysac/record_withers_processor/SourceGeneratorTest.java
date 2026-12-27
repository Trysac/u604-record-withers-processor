package io.github.trysac.record_withers_processor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import javax.lang.model.type.TypeKind;
import org.junit.jupiter.api.Test;

/** Tests of the pure source generation, without a compiler. */
class SourceGeneratorTest {

  private static RecordModel user(String pkg, boolean isPublic) {
    Component name = new Component("name", "String", TypeKind.DECLARED, false);
    Component age = new Component("age", "int", TypeKind.INT, false);
    List<Component> parts = List.of(name, age);
    return new RecordModel(pkg, "User", "User", isPublic, List.of(), List.of(), parts);
  }

  @Test
  void withersContainOneDefaultMethodPerComponent() {
    String source = SourceGenerator.withers(user("demo", true));
    assertTrue(source.startsWith("package demo;"));
    assertTrue(source.contains("public interface UserWithers {"));
    assertTrue(source.contains("default User withAge(int age) {"));
    assertTrue(source.contains("self$.age() == age"));
    assertTrue(source.contains("java.util.Objects.equals(self$.name(), name)"));
    assertTrue(source.contains("return new User(self$.name(), age);"));
    assertTrue(
        source.contains("default User copy(java.util.function.Consumer<? super UserBuilder>"));
  }

  @Test
  void defaultPackageHasNoPackageLine() {
    RecordModel model = user("", false);
    assertFalse(SourceGenerator.withers(model).contains("package "));
    assertFalse(SourceGenerator.builder(model).contains("package "));
    assertFalse(SourceGenerator.withers(model).contains("public interface"));
    assertEquals("UserWithers", model.qualified(model.withersName()));
  }

  @Test
  void builderIsStaged() {
    String source = SourceGenerator.builder(user("demo", true));
    assertTrue(source.contains("public static NameStep builder() {"));
    assertTrue(source.contains("AgeStep name(String name);"));
    assertTrue(source.contains("Ready age(int age);"));
    assertTrue(source.contains("User build();"));
  }

  @Test
  void nullableComponentsLiveInTheFinalStage() {
    Component name = new Component("name", "String", TypeKind.DECLARED, false);
    Component nick = new Component("nick", "String", TypeKind.DECLARED, true);
    List<Component> parts = List.of(name, nick);
    RecordModel model = new RecordModel("p", "p.P", "P", true, List.of(), List.of(), parts);
    String source = SourceGenerator.builder(model);
    assertTrue(source.contains("Ready nick(String nick);"));
    assertFalse(source.contains("NickStep"));
    Component only = new Component("nick", "String", TypeKind.DECLARED, true);
    RecordModel optionalOnly =
        new RecordModel("p", "p.P", "P", true, List.of(), List.of(), List.of(only));
    assertTrue(SourceGenerator.builder(optionalOnly).contains("public static Ready builder() {"));
  }

  @Test
  void genericRecordsKeepTheirBounds() {
    Component value = new Component("value", "T", TypeKind.TYPEVAR, false);
    List<String> decls = List.of("T extends Comparable<T>");
    List<String> names = List.of("T");
    List<Component> parts = List.of(value);
    RecordModel model = new RecordModel("p", "p.Box", "Box", true, decls, names, parts);
    String withers = SourceGenerator.withers(model);
    assertTrue(withers.contains("interface BoxWithers<T extends Comparable<T>> {"));
    assertTrue(withers.contains("default p.Box<T> withValue(T value) {"));
    assertTrue(withers.contains("p.Box<T> self$ = (p.Box<T>) this;"));
    String builder = SourceGenerator.builder(model);
    assertTrue(
        builder.contains("public static <T extends Comparable<T>> ValueStep<T> builder() {"));
    assertTrue(builder.contains("return new Steps<T>();"));
    String steps = "private static final class Steps<T extends Comparable<T>> implements";
    assertTrue(builder.contains(steps + " ValueStep<T>, Ready<T> {"));
  }

  @Test
  void comparesEachKindOfComponentTheRightWay() {
    List<Component> parts = new ArrayList<>();
    parts.add(new Component("f", "float", TypeKind.FLOAT, false));
    parts.add(new Component("d", "double", TypeKind.DOUBLE, false));
    parts.add(new Component("v", "int[]", TypeKind.ARRAY, false));
    parts.add(new Component("c", "char", TypeKind.CHAR, false));
    parts.add(new Component("s", "String", TypeKind.DECLARED, false));
    RecordModel model = new RecordModel("", "Mixed", "Mixed", false, List.of(), List.of(), parts);
    String source = SourceGenerator.withers(model);
    assertTrue(source.contains("Float.compare(self$.f(), f) == 0"));
    assertTrue(source.contains("Double.compare(self$.d(), d) == 0"));
    assertTrue(source.contains("self$.v() == v"));
    assertTrue(source.contains("self$.c() == c"));
    assertTrue(source.contains("java.util.Objects.equals(self$.s(), s)"));
  }

  @Test
  void generationIsDeterministic() {
    RecordModel model = user("demo", true);
    assertEquals(SourceGenerator.withers(model), SourceGenerator.withers(model));
    assertEquals(SourceGenerator.builder(model), SourceGenerator.builder(model));
  }

  @Test
  void capitalizesTheFirstCodePoint() {
    assertEquals("Name", new Component("name", "String", TypeKind.DECLARED, false).cap());
    assertEquals("\u00c9a", new Component("\u00e9a", "int", TypeKind.INT, false).cap());
    assertEquals("X", new Component("x", "int", TypeKind.INT, false).cap());
  }

  @Test
  void modelCopiesItsLists() {
    List<Component> parts = new ArrayList<>();
    RecordModel model = new RecordModel("p", "p.R", "R", true, List.of(), List.of(), parts);
    parts.add(new Component("x", "int", TypeKind.INT, false));
    assertTrue(model.components().isEmpty());
    assertEquals("", model.typeDecl());
    assertEquals("", model.typeArgs());
    assertEquals("p.R", model.recordRef());
    assertEquals("p.RBuilder", model.qualified(model.builderName()));
  }
}
