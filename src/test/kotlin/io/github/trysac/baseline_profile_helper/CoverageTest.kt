package io.github.trysac.baseline_profile_helper

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class CoverageTest {
    @TempDir
    lateinit var tempDir: Path

    private fun makeIndex(): ClassIndex {
        val jar = tempDir.resolve("test.jar")
        createJar(
            jar,
            listOf(
                TestClass("com/example/Main", listOf("start" to "(I)V")),
                TestClass("com/example/Other", listOf("foo" to "()V")),
                TestClass("com/other/Third", listOf("bar" to "()V")),
            ),
        )
        return ClassIndex.fromJar(jar)
    }

    @Test
    fun `computes coverage and dead rules`() {
        val index = makeIndex()
        val profile =
            ProfileParser.parse(
                "HSPLcom/example/Main;->start(I)V\n" +
                    "HLcom/example/Other;\n" +
                    "HLcom/nonexistent/Class;\n",
            )
        val report: CoverageReport = coverage(profile, index)
        assertEquals(2, report.coveredClasses)
        assertEquals(1, report.coveredMethods)
        assertEquals(1, report.byPackage.size)
        assertEquals("com/example", report.byPackage[0].packageName)
        assertEquals(2, report.byPackage[0].coveredClasses)
        assertEquals(1, report.byPackage[0].coveredMethods)
        assertEquals(1, report.deadRules.size)
        assertEquals("Lcom/nonexistent/Class;", report.deadRules[0].classPattern)
    }

    @Test
    fun `detects redundant rules`() {
        val profile =
            ProfileParser.parse(
                "HSPLcom/example/Main;->start(I)V\n" +
                    "HSPLcom/example/Main;\n" +
                    "SPLcom/example/Main;\n",
            )
        val redundant = redundantRules(profile)
        assertEquals(2, redundant.size)
        // The class rule covers the method rule with the same flags
        assertTrue(redundant.any { it.classPattern == "Lcom/example/Main;" && it.methodName == "start" })
        // The wider class rule with more flags makes the narrower class rule redundant
        assertTrue(
            redundant.any {
                it.classPattern == "Lcom/example/Main;" && it.methodName == null && it.flags == "SP"
            },
        )
    }

    @Test
    fun `method wildcards cover the methods they match`() {
        val report = coverage(ProfileParser.parse("HSPLcom/example/**;->**(**)**\nHLcom/**;->f?o()*\n"), makeIndex())
        assertEquals(2, report.coveredClasses)
        assertEquals(2, report.coveredMethods)
        assertEquals(emptyList<ProfileRule>(), report.deadRules)

        val dead = coverage(ProfileParser.parse("HSPLcom/example/**;->stop*(**)**\n"), makeIndex())
        assertEquals(0, dead.coveredClasses)
        assertEquals(1, dead.deadRules.size)
    }

    @Test
    fun `a rule for a constructor is not dead`() {
        val jar = tempDir.resolve("constructor.jar")
        createJar(jar, listOf(TestClass("com/example/Main", listOf("<init>" to "()V"))))
        val report = coverage(ProfileParser.parse("HSPLcom/example/Main;-><init>()V\n"), ClassIndex.fromJar(jar))
        assertEquals(1, report.coveredMethods)
        assertEquals(emptyList<ProfileRule>(), report.deadRules)
    }

    @Test
    fun `a rule inside a wider wildcard is redundant`() {
        assertEquals(
            listOf("SLcom/example/Main;->start(I)V", "SPLcom/example/*;->start(**)V", "Lcom/example/Main;"),
            redundantLines(
                "HSPLcom/example/**;->**(**)**",
                "SLcom/example/Main;->start(I)V",
                "SPLcom/example/*;->start(**)V",
                "SLcom/other/Main;->start(I)V",
                "Lcom/example/Main;",
                "Lcom/example/**;",
            ),
        )
    }

    @Test
    fun `a rule is kept when the other has fewer flags or is narrower`() {
        assertEquals(
            emptyList<String>(),
            redundantLines(
                "SLcom/example/**;->**(**)**",
                "HSLcom/example/Main;->start(I)V",
                "SLcom/**;->start(I)V",
            ),
        )
    }

    @Test
    fun `only the repeated rule of two equal rules is redundant`() {
        val profile = ProfileParser.parse("HSLcom/example/Main;->start(I)V\nSHLcom/example/Main;->start(I)V\n")
        val redundant = redundantRules(profile)
        assertEquals(1, redundant.size)
        assertEquals("SH", redundant.single().flags)
    }

    private fun redundantLines(vararg lines: String): List<String> =
        redundantRules(ProfileParser.parse(lines.joinToString("\n"))).map { rule ->
            rule.flags + rule.classPattern + rule.methodName?.let { "->$it${rule.methodDescriptor}" }.orEmpty()
        }
}
