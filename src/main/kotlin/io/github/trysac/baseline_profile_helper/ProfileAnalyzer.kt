package io.github.trysac.baseline_profile_helper

import java.nio.file.Files
import java.nio.file.Path

/**
 * Checks which classes and methods a [Profile] covers against a [ClassIndex].
 */
public fun coverage(
    profile: Profile,
    index: ClassIndex,
): CoverageReport {
    val matchedClasses = mutableSetOf<String>()
    val matchedMethods = mutableSetOf<Pair<String, ClassIndex.MethodInfo>>()
    val deadRules = mutableListOf<ProfileRule>()

    for (rule in profile.rules) {
        if (!applyRule(rule, index, matchedClasses, matchedMethods)) {
            deadRules.add(rule)
        }
    }

    // Build by-package aggregation
    val packageInfo = mutableMapOf<String, Pair<Int, Int>>()
    for (className in matchedClasses) {
        val packageName = className.substringBeforeLast('/', "")
        val current = packageInfo.getOrPut(packageName) { 0 to 0 }
        packageInfo[packageName] = current.first + 1 to current.second
    }
    for ((className, method) in matchedMethods) {
        val packageName = className.substringBeforeLast('/', "")
        val current = packageInfo.getOrPut(packageName) { 0 to 0 }
        packageInfo[packageName] = current.first to current.second + 1
    }
    val byPackage =
        packageInfo
            .map { (pkg, counts) ->
                CoverageReport.PackageCoverage(pkg, counts.first, counts.second)
            }.sortedBy { it.packageName }

    return CoverageReport(
        coveredClasses = matchedClasses.size,
        coveredMethods = matchedMethods.size,
        byPackage = byPackage,
        deadRules = deadRules,
    )
}

private fun applyRule(
    rule: ProfileRule,
    index: ClassIndex,
    matchedClasses: MutableSet<String>,
    matchedMethods: MutableSet<Pair<String, ClassIndex.MethodInfo>>,
): Boolean {
    val candidates = matchingClasses(rule.classNamePattern(), index)
    if (rule.methodName == null) {
        // class rule: marks every matching class as covered
        matchedClasses.addAll(candidates)
        return candidates.isNotEmpty()
    }
    var matched = false
    for (className in candidates) {
        val methods = index.methodsOf(className).orEmpty().filter { matchesMethod(rule, it) }
        if (methods.isNotEmpty()) {
            matched = true
            matchedClasses.add(className)
            methods.forEach { matchedMethods.add(className to it) }
        }
    }
    return matched
}

private fun matchingClasses(
    pattern: String,
    index: ClassIndex,
): List<String> =
    when {
        hasWildcard(pattern) -> index.classNames().filter { wildcardMatch(pattern, it) }
        index.hasClass(pattern) -> listOf(pattern)
        else -> emptyList()
    }

private fun matchesMethod(
    rule: ProfileRule,
    method: ClassIndex.MethodInfo,
): Boolean =
    wildcardMatch(rule.methodName.orEmpty(), method.name) &&
        wildcardMatch(rule.methodDescriptor.orEmpty(), method.descriptor)

/**
 * Returns the rules that are already covered by a wider rule in [profile].
 *
 * A rule is redundant when another rule has the same or more flags, a class pattern that includes
 * its class pattern, and no method (which is wider) or a method pattern that includes its method.
 * Wildcards are compared token by token, so an unusual inclusion can be missed but none is
 * invented. Of several equivalent rules only the first one is kept out of the result.
 */
public fun redundantRules(profile: Profile): List<ProfileRule> {
    val rules = profile.rules.withIndex()
    val byClass = rules.groupBy { it.value.classPattern }
    val wildcards = rules.filter { hasWildcard(it.value.classPattern) }
    return rules
        .filter { candidate ->
            (byClass.getValue(candidate.value.classPattern) + wildcards).any { other ->
                other.index != candidate.index &&
                    includes(other.value, candidate.value) &&
                    (other.index < candidate.index || !includes(candidate.value, other.value))
            }
        }.map { it.value }
}

private fun includes(
    wide: ProfileRule,
    narrow: ProfileRule,
): Boolean =
    wide.flags.toSet().containsAll(narrow.flags.toSet()) &&
        wildcardIncludes(wide.classNamePattern(), narrow.classNamePattern()) &&
        includesMethod(wide, narrow)

private fun includesMethod(
    wide: ProfileRule,
    narrow: ProfileRule,
): Boolean {
    val name = narrow.methodName
    val descriptor = narrow.methodDescriptor
    return when {
        wide.methodName == null -> {
            true
        }

        name == null || descriptor == null -> {
            false
        }

        else -> {
            wildcardIncludes(wide.methodName, name) &&
                wildcardIncludes(wide.methodDescriptor.orEmpty(), descriptor)
        }
    }
}

/**
 * Reads [tracePath] (one `class#method` per line, in first-use order) and returns baseline
 * profile rules (as strings) for the methods that no startup rule of [profile] covers.
 *
 * The class name is written with dots or with `/`. The trace does not say which overload ran, so
 * every overload of the method is suggested, once. A rule covers a method only when it carries the
 * `S` flag, which is also the flag of each suggested rule. A line that names a class or a method
 * that is not in [index] is skipped.
 */
public fun suggest(
    tracePath: Path,
    profile: Profile,
    index: ClassIndex,
): List<String> {
    val startupRules = profile.rules.filter { STARTUP_FLAG in it.flags }
    return Files
        .readAllLines(tracePath)
        .map { it.trim() }
        .filter { !it.startsWith("#") && "#" in it }
        .flatMap { line ->
            val className = line.substringBefore('#').replace('.', '/')
            val methodName = line.substringAfter('#')
            index
                .methodsOf(className)
                .orEmpty()
                .filter { it.name == methodName }
                .filter { method -> startupRules.none { coversMethod(it, className, method) } }
                .map { "${STARTUP_FLAG}L$className;->${it.name}${it.descriptor}" }
        }.distinct()
}

private const val STARTUP_FLAG = 'S'

private fun coversMethod(
    rule: ProfileRule,
    className: String,
    method: ClassIndex.MethodInfo,
): Boolean =
    wildcardMatch(rule.classNamePattern(), className) &&
        (rule.methodName == null || matchesMethod(rule, method))

/**
 * Sorts the rules, merges equal rules by unioning their flags, and preserves the header comments.
 *
 * Applying [normalize] twice returns the same text.
 */
public fun normalize(profile: Profile): String {
    val merged = mutableMapOf<Triple<String, String?, String?>, MutableSet<Char>>()
    for (rule in profile.rules) {
        val key = Triple(rule.classPattern, rule.methodName, rule.methodDescriptor)
        merged.getOrPut(key) { mutableSetOf() }.addAll(rule.flags.toList())
    }
    val lines = mutableListOf<String>()
    lines.addAll(profile.headerComments)
    if (lines.isNotEmpty()) lines.add("") // blank line between header and rules
    merged.entries
        .sortedWith(compareBy({ it.key.first }, { it.key.second }, { it.key.third }))
        .forEach { (key, flags) ->
            val sortedFlags = flags.sorted().joinToString("")
            val ruleString =
                buildString {
                    append(sortedFlags)
                    append(key.first)
                    if (key.second != null) {
                        append("->")
                        append(key.second)
                        append(key.third)
                    }
                }
            lines.add(ruleString)
        }
    return lines.joinToString("\n").trimEnd() + "\n"
}
