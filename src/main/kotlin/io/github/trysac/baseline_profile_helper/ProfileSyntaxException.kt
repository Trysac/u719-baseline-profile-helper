package io.github.trysac.baseline_profile_helper

/**
 * Thrown when a baseline profile text contains a line that cannot be parsed.
 *
 * @property lineNumber the 1-based line number of the offending line
 * @property line the offending line, truncated to at most 200 characters
 */
public class ProfileSyntaxException(
    public val lineNumber: Int,
    public val line: String,
) : IllegalArgumentException("invalid profile line $lineNumber: ${line.take(MAX_DISPLAYED_LINE_LENGTH)}")

private const val MAX_DISPLAYED_LINE_LENGTH = 200
