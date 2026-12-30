# Architecture

`baseline-profile-helper` is a pure Kotlin/JVM library with a thin CLI. It uses ASM to inspect JAR files without loading classes.

- `ProfileParser` parses textual baseline profile files into `Profile` objects containing `ProfileRule` instances.
- `ClassIndex` builds an immutable index of classes and methods from a JAR via ASM.
- Top-level functions (`coverage`, `redundantRules`, `suggest`, `normalize`) operate on these structures.
- `run` and `main` provide the command-line interface.

Wildcard matching (`*`, `**`, `?`) is implemented in `Wildcard.kt` and validated by property tests against a naive recursive matcher. The same file compares two patterns to find redundant rules: the comparison goes token by token, so it can miss an unusual inclusion but does not invent one.

## Decisions

- Use ASM for bytecode inspection to avoid class loading side effects.
- Wildcard semantics follow Android baseline profile conventions: `*` matches any sequence except `/`, `**` matches any sequence including `/`, `?` matches one character except `/`. The same rules apply to class names, method names and descriptors.
- `normalize` merges flags of identical rules and preserves header comments; it is idempotent.
- A startup suggestion ignores rules without the flag `S`: a method that is only marked hot is still missing from startup.
