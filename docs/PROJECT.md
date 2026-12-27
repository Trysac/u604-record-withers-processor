# Project record

## Objective

Generate `with` methods, a `copy` method and a staged builder for Java records at compile time, without reflection.

## Scope

- In scope: the public API described in [README.md](../README.md): the `@Withers` annotation, the `WithersProcessor` annotation processor, and the generated `NameWithers` interfaces and `NameBuilder` classes.
- Out of scope: classes and interfaces as targets, deep updates through nested records, Lombok, and changes to the record source.

## Timeline

| Date | Event                                                 |
| ---- | ----------------------------------------------------- |
| 2026 | Repository created from the factory utility template. |

## Effort metrics

Measured values only; a value that has not been measured stays "pending measurement".

| Metric                  | Value               |
| ----------------------- | ------------------- |
| Tokens (input / output) | 358198 / 226142     |
| Hours (human)           | pending measurement |
| Cost (USD)              | 1.3098              |
