package io.github.trysac.baseline_profile_helper

import java.io.IOException
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Path
import kotlin.system.exitProcess

private const val USAGE = "Usage: check --min-coverage <percent> <profile> <jar>"
private const val COMMAND = "check"
private const val MIN_COVERAGE_FLAG = "--min-coverage"
private const val FLAG_INDEX = 1
private const val PERCENT_INDEX = 2
private const val PROFILE_INDEX = 3
private const val JAR_INDEX = 4
private const val ARG_COUNT = 5
private const val MIN_PERCENT = 0
private const val FULL_PERCENT = 100
private const val EXIT_OK = 0
private const val EXIT_BELOW_MINIMUM = 1
private const val EXIT_USAGE = 2

private data class CheckArgs(
    val minPercent: Int,
    val profilePath: Path,
    val jarPath: Path,
)

/**
 * Command line entry point for the baseline profile helper.
 */
public fun run(
    args: Array<String>,
    out: PrintStream,
    err: PrintStream,
): Int {
    val parsed = parseArgs(args, err)
    return if (parsed == null) {
        EXIT_USAGE
    } else {
        runCheck(parsed, out, err)
    }
}

private fun parseArgs(
    args: Array<String>,
    err: PrintStream,
): CheckArgs? {
    val hasShape = args.size == ARG_COUNT && args.first() == COMMAND && args[FLAG_INDEX] == MIN_COVERAGE_FLAG
    return if (hasShape) {
        parseValues(args, err)
    } else {
        err.println(USAGE)
        null
    }
}

private fun parseValues(
    args: Array<String>,
    err: PrintStream,
): CheckArgs? {
    val rawPercent = args[PERCENT_INDEX]
    val minPercent = rawPercent.toIntOrNull()
    if (minPercent == null || minPercent !in MIN_PERCENT..FULL_PERCENT) {
        err.println("Invalid $MIN_COVERAGE_FLAG value: $rawPercent")
        return null
    }
    val profilePath = readablePath(args[PROFILE_INDEX])
    val jarPath = readablePath(args[JAR_INDEX])
    return if (profilePath != null && jarPath != null) {
        CheckArgs(minPercent, profilePath, jarPath)
    } else {
        err.println("Profile or jar file is not readable")
        null
    }
}

private fun readablePath(text: String): Path? =
    try {
        Path.of(text).takeIf { Files.isReadable(it) }
    } catch (_: InvalidPathException) {
        null
    }

private fun runCheck(
    args: CheckArgs,
    out: PrintStream,
    err: PrintStream,
): Int {
    val profile = loadProfile(args.profilePath, err)
    val index = if (profile == null) null else loadIndex(args.jarPath, err)
    return if (profile == null || index == null) {
        EXIT_USAGE
    } else {
        evaluate(profile, index, args.minPercent, out)
    }
}

private fun loadProfile(
    path: Path,
    err: PrintStream,
): Profile? =
    try {
        ProfileParser.parse(Files.readString(path))
    } catch (e: ProfileSyntaxException) {
        err.println(e.message ?: "profile syntax error")
        null
    } catch (e: IOException) {
        err.println("Failed to read profile: ${e.message}")
        null
    }

private fun loadIndex(
    path: Path,
    err: PrintStream,
): ClassIndex? =
    try {
        ClassIndex.fromJar(path)
    } catch (e: IOException) {
        err.println("Failed to read jar: ${e.message}")
        null
    }

private fun evaluate(
    profile: Profile,
    index: ClassIndex,
    minPercent: Int,
    out: PrintStream,
): Int {
    val report = coverage(profile, index)
    val totalClasses = index.classNames().size
    val coveragePercent =
        if (totalClasses == 0) {
            FULL_PERCENT
        } else {
            report.coveredClasses * FULL_PERCENT / totalClasses
        }
    val belowMinimum = coveragePercent < minPercent
    val relation = if (belowMinimum) "below" else "above"
    out.println("Coverage $coveragePercent% is $relation minimum $minPercent%")
    if (report.deadRules.isNotEmpty()) {
        out.println("Dead rules: ${report.deadRules.size}")
        report.deadRules.forEach { out.println("  ${it.toLine()}") }
    }
    return if (belowMinimum || report.deadRules.isNotEmpty()) EXIT_BELOW_MINIMUM else EXIT_OK
}

/**
 * Main entry point; delegates to [run] and exits with its return value.
 */
public fun main(args: Array<String>) {
    exitProcess(run(args, System.out, System.err))
}
