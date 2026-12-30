package io.github.trysac.baseline_profile_helper

/**
 * Wildcard matching used by class, method name and descriptor patterns.
 *
 * `*` matches zero or more characters except `/`, `**` matches zero or more characters including
 * `/`, and `?` matches exactly one character that is not `/`.
 *
 * @param pattern the wildcard pattern, without the surrounding `L` and `;`
 * @param input the class name to match, e.g. `com/example/Main`
 */
internal fun wildcardMatch(
    pattern: String,
    input: String,
): Boolean {
    if (!hasWildcard(pattern)) return pattern == input
    val dp = Array(pattern.length + 1) { BooleanArray(input.length + 1) }
    dp[pattern.length][input.length] = true
    for (p in pattern.length - 1 downTo 0) {
        for (i in input.length downTo 0) {
            dp[p][i] = matchStep(pattern, p, input, i, dp)
        }
    }
    return dp[0][0]
}

private fun matchStep(
    pattern: String,
    p: Int,
    input: String,
    i: Int,
    dp: Array<BooleanArray>,
): Boolean =
    when (pattern[p]) {
        '*' -> starStep(pattern, p, input, i, dp)
        '?' -> i < input.length && input[i] != '/' && dp[p + 1][i + 1]
        else -> i < input.length && pattern[p] == input[i] && dp[p + 1][i + 1]
    }

private fun starStep(
    pattern: String,
    p: Int,
    input: String,
    i: Int,
    dp: Array<BooleanArray>,
): Boolean {
    if (p + 1 < pattern.length && pattern[p + 1] == '*') {
        // `**` matches any sequence including `/`
        return dp[p + 2][i] || (i < input.length && dp[p][i + 1])
    }
    // `*` matches any sequence not containing '/' (including empty)
    return dp[p + 1][i] || (i < input.length && input[i] != '/' && dp[p][i + 1])
}

/** Returns `true` when [pattern] contains `*` or `?`. */
internal fun hasWildcard(pattern: String): Boolean = pattern.any { it == '*' || it == '?' }

/**
 * Returns `true` when every text matched by [narrow] is also matched by [wide].
 *
 * The comparison goes token by token, so it never reports an inclusion that does not hold; it can
 * miss one that needs several tokens together, such as `*` inside `?` followed by `*` or nothing.
 */
internal fun wildcardIncludes(
    wide: String,
    narrow: String,
): Boolean {
    if (!hasWildcard(wide)) return wide == narrow
    val wideTokens = tokens(wide)
    val narrowTokens = tokens(narrow)
    // `reach[n]` is true when the wide tokens read so far cover the first `n` narrow tokens.
    var reach = BooleanArray(narrowTokens.size + 1) { it == 0 }
    for (token in wideTokens) {
        val next = BooleanArray(narrowTokens.size + 1)
        for (n in next.indices) {
            val absorbs = n > 0 && covers(token, narrowTokens[n - 1])
            next[n] = if (token.startsWith("*")) reach[n] || (absorbs && next[n - 1]) else absorbs && reach[n - 1]
        }
        reach = next
    }
    return reach.last()
}

private val TOKEN = Regex("""\*\*|.""", RegexOption.DOT_MATCHES_ALL)

private fun tokens(pattern: String): List<String> = TOKEN.findAll(pattern).map { it.value }.toList()

private fun covers(
    wide: String,
    narrow: String,
): Boolean =
    when (wide) {
        "**" -> true
        "*" -> narrow != "/" && narrow != "**"
        "?" -> narrow != "/" && narrow != "**" && narrow != "*"
        else -> wide == narrow
    }
