package io.github.trysac.baseline_profile_helper

import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

internal data class TestClass(
    val name: String, // internal name with slash
    val methods: List<Pair<String, String>>, // name to descriptor
    val superName: String = "java/lang/Object",
)

internal fun createJar(
    path: Path,
    classes: List<TestClass>,
    extra: Map<String, ByteArray> = emptyMap(),
) {
    JarOutputStream(path.toFile().outputStream()).use { jar ->
        classes.forEach { testClass -> addClass(jar, testClass) }
        extra.forEach { (name, content) ->
            jar.putNextEntry(JarEntry(name))
            jar.write(content)
            jar.closeEntry()
        }
    }
}

private fun addClass(
    jar: JarOutputStream,
    testClass: TestClass,
) {
    val cw = ClassWriter(0)
    cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, testClass.name, null, testClass.superName, null)
    testClass.methods.forEach { (name, descriptor) -> addMethod(cw, name, descriptor) }
    cw.visitEnd()
    jar.putNextEntry(JarEntry(testClass.name + ".class"))
    jar.write(cw.toByteArray())
    jar.closeEntry()
}

private fun addMethod(
    cw: ClassWriter,
    methodName: String,
    descriptor: String,
) {
    val mv = cw.visitMethod(Opcodes.ACC_PUBLIC, methodName, descriptor, null, null)
    mv.visitCode()
    when (descriptor.substringAfterLast(')')) {
        "V" -> {
            mv.visitInsn(Opcodes.RETURN)
        }

        "I", "B", "C", "S", "Z" -> {
            mv.visitInsn(Opcodes.ICONST_0)
            mv.visitInsn(Opcodes.IRETURN)
        }

        "J" -> {
            mv.visitInsn(Opcodes.LCONST_0)
            mv.visitInsn(Opcodes.LRETURN)
        }

        "F" -> {
            mv.visitInsn(Opcodes.FCONST_0)
            mv.visitInsn(Opcodes.FRETURN)
        }

        "D" -> {
            mv.visitInsn(Opcodes.DCONST_0)
            mv.visitInsn(Opcodes.DRETURN)
        }

        else -> {
            mv.visitInsn(Opcodes.ACONST_NULL)
            mv.visitInsn(Opcodes.ARETURN)
        }
    }
    mv.visitMaxs(1, 0)
    mv.visitEnd()
}
