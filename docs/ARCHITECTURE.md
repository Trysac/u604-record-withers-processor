# Architecture

`record-withers-processor` is a JDK-only annotation processor built on `javax.annotation.processing`. It uses only the standard library.

## Components

| Class | Role |
|---|---|
| `Withers` | Marker annotation for records, with source retention and target `TYPE`. |
| `WithersProcessor` | Validates each annotated element, builds a `RecordModel`, and writes two source files through the `Filer`. |
| `RecordModel`, `Component` | Immutable descriptions of the record: package, names, type parameters and components. |
| `SourceGenerator` | Pure functions that render the withers interface and the builder as text. |

## Generated code

For `@Withers record User(String name, int age) implements UserWithers {}` the processor writes:

- `UserWithers`: an interface with one `default` method per component and a `copy(Consumer)` method. Each `with` method casts `this` to the record and returns it unchanged when the new value is equal to the current one. Otherwise it calls the canonical constructor, so the compact constructor always runs.
- `UserBuilder`: a final class with private fields, a constructor from a record instance, and a static `builder()` that returns a staged view. The staged view has one nested interface per required component, followed by a `Ready` interface that holds `build()` and the optional (`Nullable`) setters. A private nested `Steps` class implements all stages over a builder instance.

Equality used for the same-instance shortcut: `==` for boolean, byte, short, int, long, char and array components; `Float.compare` and `Double.compare` for float and double; `java.util.Objects.equals` for all other types.

## Decisions

- Output is deterministic: the generator uses no dates and no unordered iteration.
- Generated types have the visibility of the record.
- Nested records are flattened into the enclosing names, for example `OuterInnerWithers`.
- Optionality is detected by the simple name `Nullable` on the component, its accessor or its type, so any nullness annotation with that name works.
- The processor is registered in `META-INF/services/javax.annotation.processing.Processor`.
- Tests drive `javax.tools.JavaCompiler` with an in-memory file manager, so the processor runs inside the test JVM.
