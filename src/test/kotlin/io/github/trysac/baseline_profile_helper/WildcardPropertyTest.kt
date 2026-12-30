package io.github.trysac.baseline_profile_helper

import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.constraints.AlphaChars
import net.jqwik.api.constraints.Chars
import net.jqwik.api.constraints.StringLength
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

class WildcardPropertyTest {
    @Property
    fun `wildcard match agrees with naive matcher for fixed patterns`(
        @ForAll @StringLength(max = 10) @AlphaChars input: String,
    ) {
        val patterns =
            listOf(
                "com/example/*",
                "com/example/**",
                "com/?xample/*",
                "**/Main",
                "com/**/Main",
                "*",
                "**",
                "?",
            )
        for (pattern in patterns) {
            assertEquals(naiveMatch(pattern, input), wildcardMatch(pattern, input), "pattern=$pattern input=$input")
        }
    }

    private fun naiveMatch(
        pattern: String,
        input: String,
    ): Boolean = matchFrom(pattern, input, 0, 0)

    private fun matchFrom(
        pattern: String,
        input: String,
        p: Int,
        i: Int,
    ): Boolean {
        if (p == pattern.length) return i == input.length
        return when (pattern[p]) {
            '*' -> starMatch(pattern, input, p, i)
            '?' -> matchesAnyChar(input, i) && matchFrom(pattern, input, p + 1, i + 1)
            else -> matchesLiteral(pattern[p], input, i) && matchFrom(pattern, input, p + 1, i + 1)
        }
    }

    private fun starMatch(
        pattern: String,
        input: String,
        p: Int,
        i: Int,
    ): Boolean {
        val doubleStar = p + 1 < pattern.length && pattern[p + 1] == '*'
        val skip = matchFrom(pattern, input, if (doubleStar) p + 2 else p + 1, i)
        val consume = i < input.length && (doubleStar || input[i] != '/') && matchFrom(pattern, input, p, i + 1)
        return skip || consume
    }

    private fun matchesAnyChar(
        input: String,
        i: Int,
    ): Boolean = i < input.length && input[i] != '/'

    private fun matchesLiteral(
        c: Char,
        input: String,
        i: Int,
    ): Boolean = i < input.length && input[i] == c

    @Property
    fun `an included pattern matches nothing that the wider one does not`(
        @ForAll @StringLength(max = 5) @Chars('a', '/', '*', '?') wide: String,
        @ForAll @StringLength(max = 5) @Chars('a', '/', '*', '?') narrow: String,
        @ForAll @StringLength(max = 5) @Chars('a', 'b', '/') input: String,
    ) {
        if (wildcardIncludes(wide, narrow) && naiveMatch(narrow, input)) {
            assertTrue(naiveMatch(wide, input), "wide=$wide narrow=$narrow input=$input")
        }
        assertTrue(wildcardIncludes(wide, wide), "wide=$wide")
    }
}
