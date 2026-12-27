# Security notes

## Threat model

`io.github.trysac:record-withers-processor` is a compile-time annotation processor. It performs no network access and no runtime I/O. It writes source files only through the `javax.annotation.processing.Filer` of the compiler, and it uses no reflection in the generated code.

Defended:

- Generated code uses no reflection and no dynamic loading.
- Generated files are written only for records that are annotated with `@Withers`; the processor rejects classes, interfaces and private records with explicit compile errors.
- Output is deterministic, so the same input produces the same generated source.
- Generated `with` methods return the original instance when the new value is equal, so no record is mutated.

Not defended:

- The processor runs with the privileges of the compiler and trusts the annotated sources and the annotation processor path. Malicious processor code on the classpath is not detected.
- Optionality is detected by the simple name `Nullable`. Any annotation with that name, including a non-nullness one, makes a component optional in the final stage.
- The processor does not validate component values. Validation is the responsibility of the record constructor, and the generated code calls it.
- The `copy` builder and the `with` methods call the record's own equality through `java.util.Objects.equals`, so a record type with a faulty `equals` method affects the same-instance shortcut.
- Name clashes are reported only when the generated file cannot be written.

## Reporting

The repository does not define a vulnerability contact. Report issues through the repository's issue tracker.
