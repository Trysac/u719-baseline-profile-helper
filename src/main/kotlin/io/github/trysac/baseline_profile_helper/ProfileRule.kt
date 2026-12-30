package io.github.trysac.baseline_profile_helper

/**
 * A single rule from a baseline profile.
 *
 * @property flags the flags (e.g., `H`, `S`, `P`) attached to the rule; empty only for
 *   class rules such as `Lcom/example/Main;`
 * @property classPattern the class descriptor pattern, e.g. `Lcom/example/Main;`
 * @property methodName the method name pattern if this is a method rule, `null` for class rules
 * @property methodDescriptor the method descriptor pattern if this is a method rule, `null` for
 *   class rules
 */
public data class ProfileRule(
    public val flags: String,
    public val classPattern: String,
    public val methodName: String?,
    public val methodDescriptor: String?,
) {
    init {
        require(flags.isNotEmpty() || methodName == null) { "a method rule needs at least one flag" }
        require(flags.all { it.isUpperCase() }) { "flags must contain only upper-case letters" }
        require(classPattern.startsWith("L") && classPattern.endsWith(";")) {
            "class pattern must look like Lcom/example/Main;"
        }
        require((methodName == null) == (methodDescriptor == null)) {
            "method name and descriptor must be both null or both non-null"
        }
    }
}

/** The rule as one line of a profile file. */
internal fun ProfileRule.toLine(): String =
    if (methodName ==
        null
    ) {
        flags + classPattern
    } else {
        "$flags$classPattern->$methodName$methodDescriptor"
    }

/** The class pattern without the surrounding `L` and `;`. */
internal fun ProfileRule.classNamePattern(): String = classPattern.removePrefix("L").removeSuffix(";")
