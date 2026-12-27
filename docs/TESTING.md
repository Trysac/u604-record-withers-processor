# Testing

## Running

```sh
mvn test
```

## Test classes

All tests live in `src/test/java/io/github/trysac/record_withers_processor/`.

- `InMemoryCompiler.java`: test helper, not a test. It compiles sources in memory with `WithersProcessor` and the options `-Xlint:all,-auxiliaryclass,-processing -Werror`, collects the generated sources and diagnostics, and loads the compiled classes through a class loader.
- `ServiceRegistrationTest.java`: checks that `ServiceLoader` finds `WithersProcessor` through `META-INF/services`.
- `SourceGeneratorTest.java`: unit tests of the pure source generation without a compiler. It covers the `with` methods, the default package, the staged builder, nullable components in the final stage, generic bounds, the equality test for each component kind, deterministic output, capitalisation of the first code point, and the copy of the component lists in `RecordModel`.
- `WithersProcessorTest.java`: end-to-end tests that compile and run sample records. It covers equal-record results, the original record staying unchanged, `copy` keeping unset components, the staged builder, a compile error for a skipped required stage, nullable components, generic records, array components, primitive components keeping the same instance, the compact constructor running, nested and empty records, public visibility of generated types, identical output across compilations, `-Xlint:all -Werror`, the error messages for classes and private records, the name clash error, and the declared annotation and source version.
- `WithersPropertiesTest.java`: a jqwik property that generates records with up to five components of mixed types, some nullable, and checks that the generated `with`, `copy` and builder behave as on the plain record.

## Layout

Tests use only the in-memory compiler and do not read files from the repository. There are no fixture or golden files.
