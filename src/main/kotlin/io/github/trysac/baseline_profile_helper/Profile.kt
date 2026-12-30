package io.github.trysac.baseline_profile_helper

/**
 * A parsed baseline profile.
 *
 * @property rules the rules in the order they appeared
 * @property headerComments the comment lines that appeared before the first rule; preserved by
 *   [normalize]
 */
public data class Profile(
    public val rules: List<ProfileRule>,
    public val headerComments: List<String> = emptyList(),
)
