package io.github.trysac.baseline_profile_helper

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Path

class ClassIndexTest {
    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `the jar is read without loading classes`() {
        val jar = tempDir.resolve("test.jar")
        createJar(
            jar,
            listOf(
                TestClass("com/example/Main", listOf("start" to "(I)V", "other" to "()V")),
                TestClass(
                    "com/example/Box",
                    listOf("box" to "([I)Lcom/example/Box;"),
                ),
                // A class whose super class is missing, so loading it would throw
                TestClass(
                    "com/example/ShouldNotBeLoaded",
                    emptyList<Pair<String, String>>(),
                    superName = "missing/Super",
                ),
            ),
        )
        val index = ClassIndex.fromJar(jar)
        assertTrue(index.hasClass("com/example/Main"))
        assertTrue(index.hasClass("com/example/Box"))
        assertFalse(index.hasClass("nonexistent/Class"))
        val mainMethods = index.methodsOf("com/example/Main")!!
        assertEquals(2, mainMethods.size)
        assertEquals("start", mainMethods[0].name)
        assertEquals("(I)V", mainMethods[0].descriptor)
        assertTrue(index.hasMethod("com/example/Box", "box", "([I)Lcom/example/Box;"))
        assertFalse(index.hasMethod("com/example/Main", "missing", "()V"))
        // The class with throwing static initializer must not have been loaded
        assertTrue(index.hasClass("com/example/ShouldNotBeLoaded"))
    }

    @Test
    fun `constructors are indexed and version-specific classes are not`() {
        val jar = tempDir.resolve("versions.jar")
        createJar(
            jar,
            listOf(TestClass("com/example/Main", listOf("<init>" to "()V", "<clinit>" to "()V"))),
            extra = mapOf("META-INF/versions/21/com/example/Main.class" to byteArrayOf(1, 2, 3)),
        )
        val index = ClassIndex.fromJar(jar)
        assertEquals(setOf("com/example/Main"), index.classNames())
        assertEquals(listOf("<init>", "<clinit>"), index.methodsOf("com/example/Main")!!.map { it.name })
    }

    @Test
    fun `a class that cannot be read gives an io exception with its name`() {
        val futureClass = byteArrayOf(-54, -2, -70, -66, 0, 0, 127, 127, 0, 1, 0, 0)
        for (content in listOf(futureClass, byteArrayOf(1, 2, 3))) {
            val jar = tempDir.resolve("broken-${content.size}.jar")
            createJar(jar, emptyList(), extra = mapOf("com/example/Broken.class" to content))
            val exception = assertThrows<IOException> { ClassIndex.fromJar(jar) }
            assertTrue(exception.message!!.contains("com/example/Broken.class"))
        }
    }
}
