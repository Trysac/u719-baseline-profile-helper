package io.github.trysac.baseline_profile_helper

/**
 * Parses textual Android baseline profile files.
 */
public object ProfileParser {
    private val CLASS_PATTERN = Regex("L[^;\\s]+;")
    private val WILDCARD_DESCRIPTOR = Regex("\\([^()\\s]*\\)[^()\\s]+")

    /**
     * Parses [text] and returns a [Profile].
     *
     * The format is line based. Empty lines and lines starting with `#` are ignored (comments
     * before the first rule become the profile header). Every other line is either a class rule,
     * `L...;` with optional flags (upper-case letters), or a method rule, `L...;->name(desc)` with
     * at least one flag. The class, the method name and the descriptor accept the wildcards `*`,
     * `**` and `?`, as in `HSPLcom/example/Foo*;->**(**)**`.
     *
     * @throws ProfileSyntaxException when a non-comment, non-empty line cannot be parsed; the
     *   exception carries the 1-based line number
     */
    public fun parse(text: String): Profile {
        val rules = mutableListOf<ProfileRule>()
        val header = mutableListOf<String>()
        var seenRule = false
        text.lineSequence().forEachIndexed { index, rawLine ->
            val lineNumber = index + 1
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) {
                if (!seenRule && line.startsWith("#")) {
                    header.add(line)
                }
                return@forEachIndexed
            }
            seenRule = true
            rules.add(parseRule(line, lineNumber))
        }
        return Profile(rules, header)
    }

    private fun parseRule(
        line: String,
        lineNumber: Int,
    ): ProfileRule {
        val patternStart = line.indexOf('L')
        if (patternStart < 0) {
            syntaxError(lineNumber, line)
        }
        val flags = line.substring(0, patternStart)
        if (!flags.all { it.isUpperCase() }) {
            syntaxError(lineNumber, line)
        }
        val rest = line.substring(patternStart)
        val arrowIndex = rest.indexOf("->")
        if (arrowIndex < 0) {
            requireClassPattern(rest, line, lineNumber)
            return ProfileRule(flags, rest, null, null)
        }
        val classPattern = rest.substring(0, arrowIndex)
        requireClassPattern(classPattern, line, lineNumber)
        val methodPart = rest.substring(arrowIndex + 2)
        val openParen = methodPart.indexOf('(')
        if (flags.isEmpty() || openParen <= 0) {
            syntaxError(lineNumber, line)
        }
        val methodName = methodPart.substring(0, openParen)
        val descriptor = methodPart.substring(openParen)
        if (!isValidDescriptor(descriptor)) {
            syntaxError(lineNumber, line)
        }
        return ProfileRule(flags, classPattern, methodName, descriptor)
    }

    private fun isValidDescriptor(descriptor: String): Boolean =
        if (hasWildcard(descriptor)) {
            WILDCARD_DESCRIPTOR.matches(descriptor)
        } else {
            val close = endOfParameters(descriptor)
            close > 0 && isReturnType(descriptor, close + 1)
        }

    /** Index of the parenthesis that closes a valid parameter list, or -1. */
    private fun endOfParameters(descriptor: String): Int {
        var index = if (descriptor.startsWith("(")) 1 else -1
        while (index in 1 until descriptor.length && descriptor[index] != ')') {
            index = endOfFieldType(descriptor, index)
        }
        return if (index in 1 until descriptor.length) index else -1
    }

    private fun isReturnType(
        descriptor: String,
        start: Int,
    ): Boolean = descriptor.substring(start) == "V" || endOfFieldType(descriptor, start) == descriptor.length

    private fun endOfFieldType(
        descriptor: String,
        start: Int,
    ): Int {
        var index = start
        while (index < descriptor.length && descriptor[index] == '[') {
            index++
        }
        if (index >= descriptor.length) return -1
        return when (descriptor[index]) {
            'B', 'C', 'D', 'F', 'I', 'J', 'S', 'Z' -> {
                index + 1
            }

            'L' -> {
                val end = descriptor.indexOf(';', index)
                if (end < 0 || end == index + 1) -1 else end + 1
            }

            else -> {
                -1
            }
        }
    }

    private fun requireClassPattern(
        pattern: String,
        line: String,
        lineNumber: Int,
    ) {
        if (!CLASS_PATTERN.matches(pattern)) {
            syntaxError(lineNumber, line)
        }
    }

    private fun syntaxError(
        lineNumber: Int,
        line: String,
    ): Nothing = throw ProfileSyntaxException(lineNumber, line)
}
