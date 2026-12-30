package io.github.trysac.baseline_profile_helper

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class SuggestTest {
    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `suggests missing startup rules`() {
        val jar = tempDir.resolve("test.jar")
        createJar(
            jar,
            listOf(
                TestClass("com/example/Main", listOf("start" to "(I)V", "init" to "()V")),
                TestClass("com/example/Other", listOf("foo" to "()V")),
            ),
        )
        val index = ClassIndex.fromJar(jar)
        val profile = ProfileParser.parse("HSPLcom/example/Main;->start(I)V\n")
        val traceFile = tempDir.resolve("trace.txt")
        // Trace file format: one `class#method` per line, in first-use order.
        Files.writeString(
            traceFile,
            "com/example/Main#start\n" +
                "com/example/Main#init\n" +
                "com/example/Other#foo\n" +
                "com/example/Missing#bar\n",
        )
        val suggestions = suggest(traceFile, profile, index)
        assertEquals(2, suggestions.size)
        assertEquals("SLcom/example/Main;->init()V", suggestions[0])
        assertEquals("SLcom/example/Other;->foo()V", suggestions[1])
    }

    @Test
    fun `accepts dotted names, repeated lines and overloads`() {
        val jar = tempDir.resolve("overloads.jar")
        val methods = listOf("start" to "()V", "start" to "(I)V", "<init>" to "()V")
        createJar(jar, listOf(TestClass("com/example/Main", methods)))
        val trace = tempDir.resolve("overloads.txt")
        Files.writeString(trace, "com.example.Main#<init>\ncom.example.Main#start\ncom/example/Main#start\n")
        val profile = ProfileParser.parse("HSLcom/example/*;->start()*\n")
        assertEquals(
            listOf("SLcom/example/Main;-><init>()V", "SLcom/example/Main;->start(I)V"),
            suggest(trace, profile, ClassIndex.fromJar(jar)),
        )
    }

    @Test
    fun `a rule without the startup flag does not cover a startup method`() {
        val jar = tempDir.resolve("flags.jar")
        createJar(jar, listOf(TestClass("com/example/Main", listOf("start" to "()V"))))
        val index = ClassIndex.fromJar(jar)
        val trace = tempDir.resolve("flags.txt")
        Files.writeString(trace, "# comment\n\nnot a trace line\ncom.example.Main#start\n")
        val missing = listOf("SLcom/example/Main;->start()V")
        assertEquals(missing, suggest(trace, ProfileParser.parse("HPLcom/example/Main;->start()V\n"), index))
        assertEquals(missing, suggest(trace, ProfileParser.parse("Lcom/example/Main;\n"), index))
        assertEquals(emptyList<String>(), suggest(trace, ProfileParser.parse("HSLcom/example/Main;\n"), index))
    }
}
