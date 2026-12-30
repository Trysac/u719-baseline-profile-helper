# baseline-profile-helper

A Kotlin/JVM library and command-line tool for checking Android baseline profile files. It parses profile text, builds a class/method index from a JAR using ASM (without loading classes), measures coverage, detects redundant and dead rules, suggests missing startup rules, and normalizes profiles.

- **Rules:** class rules such as `Lcom/example/Main;`, with optional flags, and method rules such as `HSPLcom/example/Main;->start(I)V`, with at least one flag. The class, the method name and the descriptor accept `*` (any text without `/`), `**` (any text) and `?` (one character that is not `/`), as in `HSPLcom/example/**;->**(**)**`. Constructors are written `<init>`.
- **Coverage:** `coverage(profile, index)` counts covered classes and methods by package and lists the dead rules, the ones that match nothing.
- **Redundant rules:** `redundantRules(profile)` lists the rules inside a wider one with the same or more flags. Of several equal rules, the first one is not listed.
- **Suggestions:** `suggest(trace, profile, index)` reads one `class#method` per line, with dots or `/` in the class name, and returns the rules missing for startup. A method is covered only by a rule with the flag `S`. The trace has no descriptors, so every overload is suggested.
- **Normalization:** `normalize(profile)` sorts the rules, joins the flags of equal rules and keeps the header comments. Comments after the first rule are dropped.

**Note:** This library analyzes profiles on the JVM only. It cannot record profiles on a device, compile the binary format, or read DEX files. Rules for array classes (`[Lcom/example/Main;`) are rejected as a syntax error, and the version-specific classes of a multi-release jar are ignored.

## Installation

Until the package is published, install from the repository:

```bash
git clone https://github.com/Trysac/u719-baseline-profile-helper.git
cd u719-baseline-profile-helper
./gradlew build
```

## Usage

### Command line

The build produces a plain jar without its dependencies, so the ASM and Kotlin stdlib jars must be on the classpath too. Build the project, then run with the jar and the two jars that Gradle resolved (`runtimeClasspath`):

```bash
./gradlew build
ASM=$(find ~/.gradle -name 'asm-9.11.1.jar' | head -n 1)
KOTLIN=$(find ~/.gradle -name 'kotlin-stdlib-2.4.21.jar' | head -n 1)
java -cp "build/libs/baseline-profile-helper-0.1.0.jar:$ASM:$KOTLIN" \
  io.github.trysac.baseline_profile_helper.CliKt \
  check --min-coverage 60 profile.txt app.jar
```

The command prints `Coverage N% is above minimum M%` and exits 0, or `Coverage N% is below minimum M%` and exits 1. Dead rules also exit 1, and are listed one per line after `Dead rules: N`. Bad arguments or a file that cannot be read exit 2. The arguments must be in the order shown.

### Library

```kotlin
import io.github.trysac.baseline_profile_helper.*

fun main() {
    val profile = ProfileParser.parse("HSPLcom/example/Main;->start(I)V\n")
    val index = ClassIndex.fromJar(java.nio.file.Path.of("app.jar"))
    val report = coverage(profile, index)
    println("Covered classes: ${report.coveredClasses}")
    println("Dead rules: ${report.deadRules}")
}
```

## What was tested

The logic ran on the JVM only. Nothing ran on a device, an emulator, or iOS.

## How to verify

Run the full test suite and quality gates:

```bash
./gradlew test
java scripts/Check.java
```

For coverage details, see `build/reports/kover/html/index.html`.
