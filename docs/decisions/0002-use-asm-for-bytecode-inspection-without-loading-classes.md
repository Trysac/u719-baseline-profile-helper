# Use ASM for bytecode inspection without loading classes

Status: accepted (generated, pending human review)

## Context

The class index must read classes and methods from a JAR without triggering static initializers or other side effects.

## Decision

Use ASM's ClassReader with SKIP_CODE, SKIP_DEBUG, and SKIP_FRAMES to collect class names and method signatures.

## Consequences

The index is built safely with no class loading. ASM is added as a runtime dependency.
