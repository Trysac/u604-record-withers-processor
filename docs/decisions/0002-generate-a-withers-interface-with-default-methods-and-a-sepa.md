# Generate a withers interface with default methods and a separate staged builder

Status: accepted (generated, pending human review)

## Context

Records are final and cannot be extended, and a processor may not change the record source. Callers want to change one component without repeating the others, and to build records with compile-time checks for missing components, without reflection.

## Decision

For each @Withers record the processor writes an interface NameWithers whose default methods cast this to the record and call the canonical constructor, plus a class NameBuilder. The record opts in by implementing the interface. The builder class serves as the pre-filled copy builder, and builder() exposes it through nested stage interfaces (one per required component, then a final stage with optional Nullable setters) implemented by a private Steps class. Generated types follow the record's visibility and are named by joining enclosing names.

## Consequences

Everything is plain Java checked by the compiler, the compact constructor always runs, and output is deterministic. The user must write the implements clause. Two records can generate clashing names, which is reported as an error. The META-INF/services registration file could not be delivered in this change, so the processor must be named explicitly until it is added.
