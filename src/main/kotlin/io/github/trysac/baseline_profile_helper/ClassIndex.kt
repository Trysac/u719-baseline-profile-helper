package io.github.trysac.baseline_profile_helper

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.io.IOException
import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarFile

/**
 * Immutable index of classes and methods read from a jar without loading any class.
 */
public class ClassIndex private constructor(
    private val methodsByClass: Map<String, List<MethodInfo>>,
) {
    /**
     * A method declared by a class in the indexed jar.
     *
     * @property name the method name; `<init>` for a constructor and `<clinit>` for a static
     *   initializer
     * @property descriptor the JVM method descriptor, e.g. `(I)V`
     */
    public data class MethodInfo(
        public val name: String,
        public val descriptor: String,
    )

    /**
     * Factory functions for [ClassIndex].
     */
    public companion object {
        /**
         * Builds an index from the classes in [jarPath]. The version-specific classes of a
         * multi-release jar (`META-INF/versions`) are not included.
         *
         * @throws java.io.IOException when the jar or one of its classes cannot be read
         */
        public fun fromJar(jarPath: Path): ClassIndex {
            val map = mutableMapOf<String, List<MethodInfo>>()
            JarFile(jarPath.toFile()).use { jar ->
                jar
                    .entries()
                    .asSequence()
                    .filter { isIndexed(it.name) }
                    .forEach { entry ->
                        val (className, methods) = readClass(jar, entry)
                        map[className] = methods
                    }
            }
            return ClassIndex(map)
        }

        private fun isIndexed(entryName: String): Boolean =
            entryName.endsWith(".class") &&
                !entryName.startsWith("META-INF/") &&
                !entryName.startsWith("module-info")

        private fun readClass(
            jar: JarFile,
            entry: JarEntry,
        ): Pair<String, List<MethodInfo>> {
            val bytes = jar.getInputStream(entry).use { it.readBytes() }
            // ASM reports a class it cannot read with several kinds of runtime exception.
            return runCatching { methodsIn(ClassReader(bytes)) }.getOrElse { cause ->
                if (cause !is RuntimeException) throw cause
                throw IOException("cannot read class ${entry.name}: ${cause.message}", cause)
            }
        }

        private fun methodsIn(classReader: ClassReader): Pair<String, List<MethodInfo>> {
            val methods = mutableListOf<MethodInfo>()
            classReader.accept(
                object : ClassVisitor(Opcodes.ASM9) {
                    override fun visitMethod(
                        access: Int,
                        name: String,
                        descriptor: String,
                        signature: String?,
                        exceptions: Array<out String>?,
                    ): MethodVisitor? {
                        methods.add(MethodInfo(name, descriptor))
                        return null
                    }
                },
                ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
            )
            return classReader.className to methods
        }
    }

    /**
     * Returns the internal names (with `/`) of every class in the jar.
     */
    public fun classNames(): Set<String> = methodsByClass.keys

    /**
     * Returns `true` when [className] exists in the jar.
     */
    public fun hasClass(className: String): Boolean = methodsByClass.containsKey(className)

    /**
     * Returns the methods declared by [className], or `null` when the class is missing.
     */
    public fun methodsOf(className: String): List<MethodInfo>? = methodsByClass[className]

    /**
     * Returns `true` when [className] declares a method with [name] and [descriptor].
     */
    public fun hasMethod(
        className: String,
        name: String,
        descriptor: String,
    ): Boolean = methodsOf(className)?.any { it.name == name && it.descriptor == descriptor } == true
}
