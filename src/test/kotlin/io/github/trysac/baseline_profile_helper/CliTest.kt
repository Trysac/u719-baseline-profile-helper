package io.github.trysac.baseline_profile_helper

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

class CliTest {
    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `exit codes follow the coverage minimum`() {
        val jar = tempDir.resolve("test.jar")
        createJar(
            jar,
            listOf(
                TestClass("com/example/Main", listOf("start" to "(I)V")),
                TestClass("com/example/Other", listOf("foo" to "()V")),
            ),
        )
        val profile = tempDir.resolve("profile.txt")
        Files.writeString(profile, "HSPLcom/example/Main;->start(I)V\n")

        // Success case (coverage 50%, min 50, no dead rules)
        val success = runCli("check", "--min-coverage", "50", profile.toString(), jar.toString())
        assertEquals(0, success.first)
        assertTrue(success.second.contains("Coverage"))

        // Below minimum
        val below = runCli("check", "--min-coverage", "60", profile.toString(), jar.toString())
        assertEquals(1, below.first)
        assertTrue(below.second.contains("below minimum"))

        // Dead rules case
        val deadProfile = tempDir.resolve("dead.txt")
        Files.writeString(deadProfile, "HSPLcom/example/Main;->start(I)V\nHLcom/nonexistent/Class;\n")
        val dead = runCli("check", "--min-coverage", "50", deadProfile.toString(), jar.toString())
        assertEquals(1, dead.first)
        assertTrue(dead.second.contains("Dead rules"))

        // Bad arguments
        val bad = runCli("check", "--min-coverage", "abc", profile.toString(), jar.toString())
        assertEquals(2, bad.first)
        assertTrue(bad.third.contains("Invalid --min-coverage"))
    }

    @Test
    fun `in process check succeeds and reports below minimum`() {
        val jar = tempDir.resolve("in-process.jar")
        createJar(
            jar,
            listOf(
                TestClass("com/example/Main", listOf("start" to "(I)V")),
                TestClass("com/example/Other", listOf("foo" to "()V")),
            ),
        )
        val profile = tempDir.resolve("in-process-profile.txt")
        Files.writeString(profile, "HSPLcom/example/Main;->start(I)V\n")

        val success = runInProcess("check", "--min-coverage", "50", profile.toString(), jar.toString())
        assertEquals(0, success.first)
        assertTrue(success.second.contains("above minimum"))

        val below = runInProcess("check", "--min-coverage", "60", profile.toString(), jar.toString())
        assertEquals(1, below.first)
        assertTrue(below.second.contains("below minimum"))
    }

    @Test
    fun `in process check reports dead rules and handles empty jar`() {
        val jar = tempDir.resolve("dead.jar")
        createJar(
            jar,
            listOf(
                TestClass("com/example/Main", listOf("start" to "(I)V")),
                TestClass("com/example/Other", listOf("foo" to "()V")),
            ),
        )
        val deadProfile = tempDir.resolve("dead-in-process.txt")
        Files.writeString(deadProfile, "HSPLcom/example/Main;->start(I)V\nHLcom/nonexistent/Class;\n")
        val dead = runInProcess("check", "--min-coverage", "50", deadProfile.toString(), jar.toString())
        assertEquals(1, dead.first)
        assertEquals(
            listOf("Coverage 50% is above minimum 50%", "Dead rules: 1", "  HLcom/nonexistent/Class;"),
            dead.second.lines().filter { it.isNotEmpty() },
        )

        val emptyJar = tempDir.resolve("empty.jar")
        createJar(emptyJar, emptyList())
        val emptyProfile = tempDir.resolve("empty-profile.txt")
        Files.writeString(emptyProfile, "")
        val empty = runInProcess("check", "--min-coverage", "50", emptyProfile.toString(), emptyJar.toString())
        assertEquals(0, empty.first)
        assertTrue(empty.second.contains("above minimum"))
    }

    @Test
    fun `in process check rejects bad arguments`() {
        val jar = tempDir.resolve("args.jar")
        createJar(jar, emptyList())
        val profile = tempDir.resolve("args-profile.txt")
        Files.writeString(profile, "")
        val missing = tempDir.resolve("missing.txt")

        val noArgs = runInProcess()
        assertEquals(2, noArgs.first)
        assertTrue(noArgs.third.contains("Usage"))
        val wrongShape = runInProcess("check", "--min-coverage", "50", profile.toString())
        assertEquals(2, wrongShape.first)
        assertTrue(wrongShape.third.contains("Usage"))
        val wrongOrder = runInProcess("check", profile.toString(), jar.toString(), "--min-coverage", "50")
        assertEquals(2, wrongOrder.first)
        val extra = runInProcess("check", "--min-coverage", "50", profile.toString(), jar.toString(), "extra")
        assertEquals(2, extra.first)
        val badPath = runInProcess("check", "--min-coverage", "50", "bad\u0000path", jar.toString())
        assertEquals(2, badPath.first)
        assertTrue(badPath.third.contains("not readable"))
        val notANumber = runInProcess("check", "--min-coverage", "abc", profile.toString(), jar.toString())
        assertEquals(2, notANumber.first)
        assertTrue(notANumber.third.contains("Invalid --min-coverage"))
        val outOfRange = runInProcess("check", "--min-coverage", "101", profile.toString(), jar.toString())
        assertEquals(2, outOfRange.first)
        assertTrue(outOfRange.third.contains("Invalid --min-coverage"))
        val unreadable = runInProcess("check", "--min-coverage", "50", missing.toString(), jar.toString())
        assertEquals(2, unreadable.first)
        assertTrue(unreadable.third.contains("not readable"))
    }

    @Test
    fun `in process check reports syntax and io errors`() {
        val jar = tempDir.resolve("io.jar")
        createJar(jar, emptyList())
        val badProfile = tempDir.resolve("bad-profile.txt")
        Files.writeString(badProfile, "not a rule\n")
        val syntax = runInProcess("check", "--min-coverage", "50", badProfile.toString(), jar.toString())
        assertEquals(2, syntax.first)
        assertTrue(syntax.third.contains("invalid profile line"))

        val emptyProfile = tempDir.resolve("io-profile.txt")
        Files.writeString(emptyProfile, "")
        val badJar = tempDir.resolve("bad.jar")
        Files.writeString(badJar, "not a jar")
        val jarError = runInProcess("check", "--min-coverage", "50", emptyProfile.toString(), badJar.toString())
        assertEquals(2, jarError.first)
        assertTrue(jarError.third.contains("Failed to read jar"))

        val directory = Files.createDirectory(tempDir.resolve("profile-dir"))
        val profileError = runInProcess("check", "--min-coverage", "50", directory.toString(), jar.toString())
        assertEquals(2, profileError.first)
        assertTrue(profileError.third.contains("Failed to read profile"))
    }

    private fun runInProcess(vararg args: String): Triple<Int, String, String> {
        val outBytes = ByteArrayOutputStream()
        val errBytes = ByteArrayOutputStream()
        val out = PrintStream(outBytes)
        val err = PrintStream(errBytes)
        val code = run(arrayOf(*args), out, err)
        out.flush()
        err.flush()
        return Triple(code, outBytes.toString(), errBytes.toString())
    }

    private fun runCli(vararg args: String): Triple<Int, String, String> {
        val javaHome = System.getProperty("java.home")
        val javaBin = Path.of(javaHome, "bin", "java").toString()
        val classpath = System.getProperty("java.class.path")
        val process =
            ProcessBuilder(
                javaBin,
                "-cp",
                classpath,
                "io.github.trysac.baseline_profile_helper.CliKt",
                *args,
            ).redirectErrorStream(false).start()
        val output = process.inputStream.bufferedReader().readText()
        val error = process.errorStream.bufferedReader().readText()
        val exitCode = process.waitFor(10, TimeUnit.SECONDS)
        assertTrue(exitCode, "Process timed out")
        return Triple(process.exitValue(), output, error)
    }
}
