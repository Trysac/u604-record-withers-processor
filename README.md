# record-withers-processor

Annotation processor that adds `with` methods, a `copy` method and a staged builder to Java records at compile time, without reflection.

Changing one component of a record means calling its constructor with every other value. For each record marked `@Withers`, this processor generates an interface with one `with` method per component, a `copy` method and a builder class. The generated code is plain Java, checked by the compiler.

## Install

The package is not published to a registry. Build and install it from the repository:

```
git clone https://github.com/Trysac/u604-record-withers-processor.git
cd u604-record-withers-processor
mvn install
```

Add `io.github.trysac:record-withers-processor` (use the version declared in `pom.xml`) to the project that owns the records, with scope `provided`, and put it on the annotation processor path. The artifact registers `io.github.trysac.record_withers_processor.WithersProcessor` in `META-INF/services/javax.annotation.processing.Processor`, so javac discovers it there. With plain `javac` you can also pass `-processor io.github.trysac.record_withers_processor.WithersProcessor` explicitly.

## Usage

```java
import io.github.trysac.record_withers_processor.Withers;

@Withers
record User(String name, int age) implements UserWithers {}

// elsewhere:
User older = new User("Ana", 30).withAge(31);
User renamed = older.copy(b -> b.name("Eva").age(5));
User built = UserBuilder.builder().name("Ana").age(30).build();
```

- `withAge(30)` on a record whose age is 30 returns the same instance. A `with` call never changes the original record.
- `copy` passes a builder pre-filled with the current values to the lambda.
- `UserBuilder.builder()` is staged: code that skips `name` or `age` does not compile.
- A component whose annotation has the simple name `Nullable` is optional in the final stage of the builder.
- Generic records (for example `Pair<A, B>`), array components and nested records are supported.
- The compact constructor always runs, so `withAge(-1)` lets its `IllegalArgumentException` reach the caller.

The generated types have the visibility of the record: they are public only when the record and all its enclosing types are public. A nested record `Outer.Inner` generates `OuterInnerWithers` and `OuterInnerBuilder` in the same package.

## API summary

- `@Withers` (source retention, target `TYPE`): marks a record for processing.
- Generated `NameWithers` interface: one default method `withComponent(value)` per component, and `copy(Consumer<? super NameBuilder>)`.
- Generated `NameBuilder` class: static `builder()` returns the first stage of the staged builder; each stage has one setter per component; the final stage has `build()` and the optional setters; `NameBuilder` also has a constructor from a record instance used by `copy`.
- Optional components: a component, its accessor or its type annotated with an annotation whose simple name is `Nullable`.
- Options: none. The processor reads no compiler options.

Errors reported at compile time:

- `@Withers can only be applied to records` when the annotated element is a class or interface.
- `@Withers needs a record that is not private` when the record or an enclosing type is private.
- `@Withers could not generate <qualified name>` when a generated file cannot be written, for example when a generated name clashes with an existing type.

## Limits

The processor supports only records. Classes and interfaces are rejected. Private records are rejected, because the generated types must be able to refer to them. Deep updates through nested records, Lombok integration and changes to the record source are not supported. The processor does not check component values itself; validation is done by the record constructor.

See [SECURITY.md](docs/SECURITY.md) for the threat model.

## How to verify

```
mvn test
```

The tests compile sample records in memory with `-Xlint:all -Werror`, run them, and compare the generated source of two compilations for equality. They use no network.

## License

MIT.
