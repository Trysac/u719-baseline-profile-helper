package io.github.trysac.baseline_profile_helper

import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.constraints.IntRange
import org.junit.jupiter.api.Assertions.assertEquals
import org.objectweb.asm.Type

class DescriptorPropertyTest {
    @Property
    fun `descriptor for int array argument is correct`(
        @ForAll @IntRange(min = 1, max = 4) arrayDepth: Int,
    ) {
        val intArrayDescriptor = Type.getMethodDescriptor(Type.getObjectType("com/example/Box"), Type.getType("[I"))
        assertEquals(
            "([I)Lcom/example/Box;",
            intArrayDescriptor,
            "descriptor of com.example.Box with an int[] argument",
        )

        val arrayDescriptor = "[".repeat(arrayDepth) + "I"
        val descriptor = Type.getMethodDescriptor(Type.getObjectType("com/example/Box"), Type.getType(arrayDescriptor))
        assertEquals("(" + arrayDescriptor + ")Lcom/example/Box;", descriptor)
        // Reverse: parse descriptor and check argument and return types
        val argTypes = Type.getArgumentTypes(descriptor)
        assertEquals(1, argTypes.size)
        assertEquals(Type.getType(arrayDescriptor), argTypes[0])
        assertEquals(Type.getObjectType("com/example/Box"), Type.getReturnType(descriptor))
    }
}
